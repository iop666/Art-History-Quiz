#!/usr/bin/env python3
"""Build normalized Art-Books packages for the two built-in textbooks.

Pipeline:
  1. Read the two OCR markdown sources (latest edition as base, other batch as cross-check).
  2. Clean OCR noise, rebuild the part/chapter/section tree from body headings.
  3. Summarize every section into a knowledge point with keywords and a difficulty index.
  4. Merge curated question banks (tools/question_bank/*.json) and validate every citation.
  5. Write built-in package JSON and the Art-Books repository layout (index, covers, images).

Usage:
  python tools/build_art_books.py --ocr-dir "/path/to/ocr-md" --repo-out "/path/to/Art-Books"
"""
from __future__ import annotations

import argparse
import json
import math
import re
import shutil
import sys
from collections import Counter, OrderedDict
from dataclasses import dataclass, field
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CONTENT_UPDATED_AT = "2026-12-20"

CN_NUM = {"一": 1, "二": 2, "三": 3, "四": 4, "五": 5, "六": 6, "七": 7, "八": 8, "九": 9, "十": 10}


def cn_number(text: str) -> int:
    if text == "十":
        return 10
    if "十" in text:
        left, _, right = text.partition("十")
        tens = CN_NUM.get(left, 1) if left else 1
        ones = CN_NUM.get(right, 0) if right else 0
        return tens * 10 + ones
    return CN_NUM.get(text, 0)


HEADING_RE = re.compile(r"^第([一二三四五六七八九十]+)(编|章|节)[\s　：:·、.]*(.+?)$")

CORRECTIONS = [
    ("水画家与作品", "山水画家与作品"),
    ("中國書年出版社", "中国青年出版社"),
    ("中國青年出版社", "中国青年出版社"),
    ("王 鋪", "王 镛"),
    ("王鋪", "王镛"),
    ("增訂本", "增订本"),
    ("彩插增訂版", "彩插增订版"),
    ("美術", "美术"),
    ("藝術", "艺术"),
    ("中國", "中国"),
    ("國", "国"),
    ("濤", "涛"),
    ("麗", "丽"),
    ("權", "权"),
    ("蘇", "苏"),
]


def fix_ocr(text: str) -> str:
    for old, new in CORRECTIONS:
        text = text.replace(old, new)
    return text


def normalize_line(line: str) -> str:
    line = line.strip()
    if not line:
        return ""
    line = re.sub(r"<[^>]+>", "", line)
    line = re.sub(r"^\s*#{1,6}\s*", "", line)
    line = fix_ocr(line)
    line = line.replace("\u3000", " ").replace("\xa0", " ")
    line = re.sub(r"[ \t]+", " ", line).strip()
    # Remove spaces between CJK characters.
    line = re.sub(r"(?<=[\u4e00-\u9fff])\s+(?=[\u4e00-\u9fff])", "", line)
    line = re.sub(r"(?<=[\u4e00-\u9fff])\s+(?=[，。；：、！？）》」』])", "", line)
    line = re.sub(r"(?<=[（《「『])\s+(?=[\u4e00-\u9fff])", "", line)
    return line


def is_noise_line(line: str, book_short: str) -> bool:
    if not line:
        return True
    if re.fullmatch(r"\d{1,4}", line) or re.fullmatch(r"[IVXLCDM]{1,6}", line):
        return True
    if re.fullmatch(r"\d{1,4}\s*" + re.escape(book_short) + r"\s*\d{0,4}", line):
        return True
    if re.fullmatch(re.escape(book_short) + r"\s*\d{0,4}", line):
        return True
    if re.match(r"^图\s*\d+\s*[-—–]\s*\d+", line):
        return True
    if re.match(r"^图\s*\d+\s*[-—–]", line):
        return True
    if re.match(r"^彩插?\s*[-—–]?\s*\d+", line):
        return True
    if re.match(r"^彩\s*[-—–]\s*\d+", line):
        return True
    if line.startswith("[General Information]"):
        return True
    if line.startswith("www.") or line.startswith("http"):
        return True
    return False


@dataclass
class Section:
    number: int
    title: str
    raw_title: str
    lines: list[str] = field(default_factory=list)
    kp_id: str = ""
    summary: str = ""
    content: str = ""
    keywords: list[str] = field(default_factory=list)
    difficulty: int = 60
    key_points: list[str] = field(default_factory=list)
    source_excerpt: str = ""
    importance: str = "基础"
    priority: int = 1


@dataclass
class Chapter:
    part_no: int
    part_title: str
    number: int
    title: str
    sections: list[Section] = field(default_factory=list)
    unit_id: str = ""
    modules: list[str] = field(default_factory=list)
    summary: str = ""


@dataclass
class Part:
    number: int
    title: str
    chapters: list[Chapter] = field(default_factory=list)


def parse_cn(path: Path) -> list[Part]:
    raw_lines = [l.strip() for l in path.read_text(encoding="utf-8").splitlines() if l.strip()]
    # Body starts at the first "第一编 史前及先秦美术" heading after front matter (color plates/CIP).
    start = 0
    for i, l in enumerate(raw_lines):
        if i > 150 and re.match(r"^第一编\s*史前及先秦美术$", normalize_line(l)):
            start = i
            break
    parts: list[Part] = []
    cur_part: Part | None = None
    cur_chapter: Chapter | None = None
    cur_section: Section | None = None
    for raw in raw_lines[start:]:
        line = normalize_line(raw)
        if not line:
            continue
        m = HEADING_RE.match(line)
        if m and len(line) <= 46:
            num_cn, kind, title = m.groups()
            title = title.strip()
            if kind == "编":
                cur_part = Part(cn_number(num_cn), f"第{num_cn}编 {title}")
                parts.append(cur_part)
                cur_chapter = None
                cur_section = None
                continue
            if kind == "章" and cur_part is not None:
                cur_chapter = Chapter(cur_part.number, cur_part.title, cn_number(num_cn), f"第{num_cn}章 {title}")
                cur_part.chapters.append(cur_chapter)
                cur_section = None
                continue
            if kind == "节" and cur_chapter is not None:
                cur_section = Section(cn_number(num_cn), f"第{num_cn}节 {title}", line)
                cur_chapter.sections.append(cur_section)
                continue
        if cur_section is None:
            continue
        if is_noise_line(line, "中国美术简史"):
            continue
        # Skip running headers/footers.
        if cur_chapter and line in (cur_chapter.title, cur_part.title if cur_part else ""):
            continue
        if line in (cur_section.title, cur_section.raw_title):
            continue
        cur_section.lines.append(line)
    # Reading order in the OCR batch places "第二章 书法篆刻艺术" after chapter 5; restore numeric order.
    for part in parts:
        part.chapters.sort(key=lambda c: c.number)
    parts.sort(key=lambda p: p.number)
    return parts


def parse_world(path: Path) -> list[Part]:
    raw_lines = [l.strip() for l in path.read_text(encoding="utf-8").splitlines() if l.strip()]
    start = 0
    seen_ch1_body = False
    for i, l in enumerate(raw_lines):
        n = normalize_line(l)
        if n == "第一章 原始、古代美术":
            if seen_ch1_body:
                start = i
                break
            seen_ch1_body = True
    part = Part(1, "外国美术简史")
    cur_chapter: Chapter | None = None
    cur_section: Section | None = None
    last_ch_num = 0
    for raw in raw_lines[start:]:
        line = normalize_line(raw)
        if not line:
            continue
        m = HEADING_RE.match(line)
        if m and len(line) <= 46 and m.group(2) in ("章", "节"):
            num_cn, kind, title = m.groups()
            title = title.strip()
            if kind == "章":
                num = cn_number(num_cn)
                if num == last_ch_num:
                    continue
                cur_chapter = Chapter(1, "外国美术简史", num, f"第{num_cn}章 {title}")
                part.chapters.append(cur_chapter)
                cur_section = None
                last_ch_num = num
                continue
            if kind == "节" and cur_chapter is not None:
                cur_section = Section(cn_number(num_cn), f"第{num_cn}节 {title}", line)
                cur_chapter.sections.append(cur_section)
                continue
        if cur_section is None:
            continue
        if is_noise_line(line, "外国美术简史"):
            continue
        if cur_chapter and line in (cur_chapter.title,):
            continue
        if line in (cur_section.title, cur_section.raw_title):
            continue
        cur_section.lines.append(line)
    part.chapters.sort(key=lambda c: c.number)
    return [part]


# ----------------------------------------------------------------------------
# Knowledge point summarization
# ----------------------------------------------------------------------------

ART_TERMS = [
    # Chinese art history
    "彩陶", "黑陶", "青铜器", "甲骨文", "金文", "帛画", "画像石", "画像砖", "壁画", "陶俑", "兵马俑",
    "霍去病墓", "石雕", "隶书", "草书", "楷书", "行书", "篆刻", "佛教", "石窟", "敦煌", "云冈", "龙门",
    "顾恺之", "谢赫", "六法", "传神", "山水画", "人物画", "花鸟画", "界画", "青绿山水", "水墨画", "文人画",
    "皴法", "三远", "院体", "减笔", "工笔", "写意", "没骨", "白描", "风俗画", "青花", "釉里红", "青瓷",
    "白瓷", "唐三彩", "漆器", "织锦", "园林", "木构", "斗拱", "佛塔", "寺观", "画院", "南北宗", "吴门",
    "四僧", "四王", "扬州八怪", "木刻", "版画", "年画", "月份牌", "海上画派", "岭南画派", "新兴木刻",
    "甲骨", "玉器", "陶瓷", "书法", "篆书", "八大山人", "石涛", "董其昌", "赵孟頫", "倪瓒", "王蒙",
    "黄公望", "吴镇", "沈周", "文徵明", "唐寅", "仇英", "徐渭", "陈洪绶", "郑板桥", "金农", "吴昌硕",
    # World art history
    "旧石器", "洞窟壁画", "拉斯科", "阿尔塔米拉", "母神", "巨石", "两河流域", "楔形文字", "汉谟拉比",
    "金字塔", "狮身人面像", "正面律", "爱琴", "希腊", "柱式", "帕特农", "古典时期", "希腊化", "拉奥孔",
    "罗马", "万神庙", "凯旋门", "拱券", "拜占庭", "镶嵌画", "圣索菲亚", "罗马式", "哥特式", "玫瑰窗",
    "彩色玻璃", "文艺复兴", "人文主义", "透视", "明暗法", "渐隐法", "达·芬奇", "米开朗基罗", "拉斐尔",
    "威尼斯画派", "提香", "尼德兰", "凡·艾克", "油画", "丢勒", "版画", "巴洛克", "卡拉瓦乔", "贝尼尼",
    "鲁本斯", "伦勃朗", "维米尔", "荷兰画派", "古典主义", "普桑", "洛可可", "华托", "新古典主义", "大卫",
    "浪漫主义", "德拉克洛瓦", "现实主义", "库尔贝", "印象派", "莫奈", "光色", "德加", "修拉", "点彩",
    "后印象派", "塞尚", "梵高", "高更", "罗丹", "雕塑", "野兽派", "马蒂斯", "立体主义", "毕加索",
    "表现主义", "蒙克", "达达", "杜尚", "超现实主义", "达利", "抽象", "蒙德里安", "康定斯基", "波普",
    "浮世绘", "葛饰北斋", "歌川广重", "雪舟", "狩野派", "细密画", "吴哥", "印度", "湿婆", "佛教美术",
    "诺克", "贝宁", "玛雅", "印加", "阿兹特克", "奥尔梅克", "马丘比丘", "非洲", "拉丁美洲",
]


def split_sentences_intelligent(text: str) -> list[str]:
    """Split on sentence punctuation while keeping quoted passages intact."""
    out: list[str] = []
    buf: list[str] = []
    quote_depth = 0
    for ch in text:
        if ch == "“":
            quote_depth += 1
        elif ch == "”" and quote_depth > 0:
            quote_depth -= 1
        buf.append(ch)
        if quote_depth == 0 and ch in "。！？；":
            sent = "".join(buf).strip()
            if sent:
                out.append(sent)
            buf = []
    tail = "".join(buf).strip()
    if tail:
        out.append(tail)
    return out


def merge_ocr_lines(lines: list[str]) -> list[str]:
    """Rebuild paragraphs from OCR lines that were wrapped mid-sentence or mid-word."""
    paragraphs: list[str] = []
    buf = ""
    for raw in lines:
        line = raw.strip()
        if not line:
            continue
        if is_likely_caption_tail(line):
            continue
        if not buf:
            buf = line
            continue
        ends_terminal = bool(re.search(r"[。！？；][”」）)]?$", buf))
        if ends_terminal and len(buf) > 8:
            paragraphs.append(buf)
            buf = line
            continue
        if len(buf) <= 12 and not re.search(r"[，。！？；：、,.!?;:]", buf) and len(line) > 12:
            # Short subheading followed immediately by body text.
            buf = buf + "：" + line
            continue
        # Continuation of the previous paragraph.
        if re.search(r"[A-Za-z0-9]$", buf) and re.match(r"^[A-Za-z0-9]", line):
            buf = buf + " " + line
        else:
            buf = buf + line
    if buf:
        paragraphs.append(buf)
    return paragraphs


def is_likely_caption_tail(line: str) -> bool:
    if len(line) > 46:
        return False
    if re.search(r"[。！？；]", line):
        return False
    if re.search(r"\d+(\.\d+)?\s*(厘米|cm|米|毫米|千克|克)|出土$|藏$|旧石器时代晚期$|新石器时代", line) and not re.search(r"[，、：]", line):
        return True
    if len(line) <= 18 and re.search(r"^(旧石器|新石器|商代|西周|春秋|战国|秦|汉|唐|宋|元|明|清|公元前|约)", line) and not re.search(r"[，。；：、]", line):
        return True
    return False


def clean_sentences(lines: list[str]) -> list[str]:
    """Rebuild paragraphs, strip figure references and split into complete sentences."""
    text = "\n".join(merge_ocr_lines(lines))
    text = re.sub(r"[（(]图\s*\d+\s*[-—–]\s*\d+[^）)]*[）)]", "", text)
    text = re.sub(r"（彩插\s*[-—–]?\s*\d+[^）]*）", "", text)
    sentences: list[str] = []
    for paragraph in text.split("\n"):
        p = paragraph.strip()
        if not p:
            continue
        for sentence in split_sentences_intelligent(p):
            s = sentence.strip()
            if len(s) >= 2:
                sentences.append(s)
    return sentences


def shorten_sentence(sentence: str, limit: int = 170) -> str:
    if len(sentence) <= limit:
        return sentence
    cut = sentence[:limit]
    idx = max(cut.rfind("，"), cut.rfind("；"), cut.rfind("、"))
    if idx >= limit * 0.65:
        cut = cut[:idx]
    return cut.rstrip("，、；：") + "……"


def extract_keywords(title: str, text: str) -> list[str]:
    found = [t for t in ART_TERMS if t in text or t in title]
    works = re.findall(r"《([^》]{2,18})》", text)
    works = [w for w in works if "图" not in w or len(w) <= 12]
    title_parts = [re.sub(r"^第[一二三四五六七八九十]+节\s*", "", title)]
    title_parts += re.split(r"[、，,：:与和及]", title_parts[0])
    result: list[str] = []
    for item in title_parts + found + works[:3]:
        item = item.strip()
        if 2 <= len(item) <= 12 and item not in result:
            result.append(item)
        if len(result) >= 7:
            break
    return result[:7]


def summarize_section(title: str, lines: list[str], book: str) -> tuple[str, str, list[str], int]:
    sentences = clean_sentences(lines)
    if not sentences:
        return f"{title}为本章节的核心内容。", f"核心概述：{title}为本章节的核心内容。", [title], 45
    keywords = extract_keywords(title, "\n".join(lines))
    long_sents = [s for s in sentences if len(s) >= 22]
    first_long = long_sents[0] if long_sents else max(sentences, key=len)
    lead_sents = [first_long]
    if len(first_long) < 70:
        for s in sentences:
            if s != first_long and len(s) >= 20:
                lead_sents.append(s)
                if sum(len(x) for x in lead_sents) >= 100:
                    break
    lead = "".join(lead_sents)
    if len(lead) > 190:
        lead = shorten_sentence(lead, 190)
    summary = lead[:136].rstrip("，、；：") + ("……" if len(lead) > 136 else "")

    def score(s: str) -> float:
        sc = 0.0
        if re.search(r"《[^》]+》", s):
            sc += 3.0
        if re.search(r"代表|最早|首先|开创|奠定|标志|著称|特点|特色|主张|提出|形成|发展|高峰|成熟|转变|影响|重要|杰出", s):
            sc += 2.2
        if re.search(r"\d{3,4}\s*年|公元前|世纪|时期|时代|朝代|文化|遗址", s):
            sc += 1.8
        if any(k in s for k in keywords):
            sc += 1.8
        sc += min(2.4, 0.4 * sum(1 for t in ART_TERMS if t in s))
        if "、" in s and len(s) > 30:
            sc += 0.5
        if len(s) > 140:
            sc -= 0.8
        if len(s) < 16:
            sc -= 1.5
        return sc

    raw_len = len("\n".join(lines))
    target_bullets = 10 if raw_len > 1500 else 8 if raw_len > 850 else 6 if raw_len > 380 else 4
    target_bullets = max(target_bullets, min(3, len(sentences)))
    ranked = sorted(range(len(sentences)), key=lambda i: score(sentences[i]), reverse=True)
    chosen: list[int] = []
    total_chars = 0
    for i in ranked:
        s = sentences[i]
        if s == lead or s in lead or any(s in sentences[j] or sentences[j] in s for j in chosen):
            continue
        if len(s) < 14 and not re.search(r"《|代表|最早|提出", s):
            continue
        chosen.append(i)
        total_chars += len(s)
        if len(chosen) >= target_bullets or total_chars >= 900:
            break
    if len(chosen) < min(3, len(sentences)):
        for i, s in enumerate(sentences):
            if i not in chosen and s != lead and len(s) >= 10:
                chosen.append(i)
                if len(chosen) >= 3:
                    break
    chosen.sort()
    bullets = [shorten_sentence(sentences[i], 190) for i in chosen]
    bullet_text = "\n".join(f"{idx + 1}. {b}" for idx, b in enumerate(bullets))
    content = f"核心概述：{lead}\n\n关键要点：\n{bullet_text}"
    difficulty = compute_kp_difficulty(title, lead, bullets, keywords)
    return summary, content, keywords, difficulty


def compute_kp_difficulty(title: str, lead: str, bullets: list[str], keywords: list[str]) -> int:
    """0–100 rubric: memorization load / abstraction / detail density / synthesis & confusion."""
    full = title + lead + "\n".join(bullets)
    works = len(re.findall(r"《[^》]+》", full))
    dates = len(re.findall(r"公元前|公元|\d{2,4}\s*年|世纪", full))
    a = min(22.0, 2 + works * 1.6 + dates * 1.2)
    abstract_terms = len(re.findall(r"理论|观念|思想|审美|风格|主张|体系|精神|意境|气韵|特征|规律|本质|象征|人文主义", full))
    b = min(22.0, 2 + abstract_terms * 2.5)
    c = min(22.0, 2 + len(full) / 120.0)
    critical = len(re.findall(r"最早|首先|代表|转变|区别|不同|开创|奠定", full))
    d = min(22.0, 2 + len(keywords) * 0.8 + (2 if len(bullets) >= 7 else 0) + (2 if critical >= 2 else 0))
    score = 10 + a + b + c + d
    return int(max(25, min(95, round(score))))


# ----------------------------------------------------------------------------
# Chapter-to-module mapping
# ----------------------------------------------------------------------------

SHARED_MODULES = {
    "origins-art": "原始美术与艺术起源",
    "ancient-civilizations": "古代文明与青铜美术",
    "religious-art": "宗教美术与石窟寺庙",
    "portrait-art": "人物画与肖像艺术",
    "landscape-nature": "山水画与自然风景",
    "printmaking-art": "版画与图像传播",
    "sculpture-art": "雕塑艺术",
    "modern-art": "近现代美术与革新",
    "art-theory": "画论与艺术理论",
    "craft-design": "工艺美术与设计",
    "chinese-painting": "中国画",
    "chinese-calligraphy": "书法篆刻",
    "chinese-architecture": "中国建筑",
    "chinese-craft": "中国工艺美术",
    "renaissance-art": "文艺复兴美术",
    "baroque-art": "17–18世纪欧洲美术",
    "19c-art": "19世纪欧美美术",
    "medieval-art": "欧洲中世纪美术",
    "asian-art": "亚洲美术",
    "african-american-art": "非洲与拉丁美洲古代美术",
}

CN_MODULE_MAP = {
    (1, 1): ["origins-art", "ancient-civilizations", "chinese-craft"],
    (1, 2): ["ancient-civilizations", "sculpture-art", "chinese-craft", "art-theory"],
    (2, 1): ["portrait-art", "chinese-painting"],
    (2, 2): ["chinese-painting", "sculpture-art"],
    (2, 3): ["chinese-calligraphy", "art-theory"],
    (2, 4): ["sculpture-art", "chinese-craft"],
    (2, 5): ["chinese-architecture"],
    (2, 6): ["chinese-craft", "craft-design"],
    (3, 1): ["portrait-art", "chinese-painting", "art-theory"],
    (3, 2): ["portrait-art", "landscape-nature", "chinese-painting", "art-theory"],
    (3, 3): ["chinese-calligraphy", "art-theory"],
    (3, 4): ["sculpture-art", "religious-art"],
    (3, 5): ["religious-art", "sculpture-art", "chinese-architecture"],
    (3, 6): ["chinese-architecture", "religious-art"],
    (3, 7): ["chinese-craft", "craft-design"],
    (4, 1): ["landscape-nature", "chinese-painting", "portrait-art", "art-theory"],
    (4, 2): ["landscape-nature", "chinese-painting", "art-theory"],
    (4, 3): ["chinese-calligraphy", "art-theory"],
    (4, 4): ["chinese-architecture", "sculpture-art", "religious-art"],
    (4, 5): ["chinese-craft", "craft-design"],
    (5, 1): ["chinese-painting", "landscape-nature", "portrait-art", "art-theory"],
    (5, 2): ["chinese-calligraphy", "art-theory"],
    (5, 3): ["printmaking-art", "religious-art", "chinese-painting"],
    (5, 4): ["chinese-architecture", "sculpture-art", "religious-art"],
    (5, 5): ["chinese-craft", "craft-design"],
    (6, 1): ["chinese-painting", "modern-art", "landscape-nature"],
    (6, 2): ["chinese-calligraphy", "modern-art"],
    (6, 3): ["modern-art", "chinese-painting", "portrait-art"],
    (6, 4): ["printmaking-art", "modern-art"],
    (6, 5): ["printmaking-art", "modern-art"],
    (6, 6): ["sculpture-art", "modern-art"],
    (6, 7): ["chinese-architecture", "modern-art"],
    (6, 8): ["chinese-craft", "modern-art"],
}

WORLD_MODULE_MAP = {
    1: ["origins-art", "ancient-civilizations", "sculpture-art", "religious-art"],
    2: ["religious-art", "medieval-art", "sculpture-art", "art-theory"],
    3: ["renaissance-art", "portrait-art", "religious-art", "printmaking-art", "art-theory"],
    4: ["baroque-art", "portrait-art", "landscape-nature", "sculpture-art"],
    5: ["19c-art", "landscape-nature", "portrait-art", "sculpture-art", "modern-art"],
    6: ["modern-art", "sculpture-art", "printmaking-art"],
    7: ["asian-art", "printmaking-art", "religious-art", "sculpture-art"],
    8: ["african-american-art", "sculpture-art", "origins-art"],
}


def extract_key_points(content: str, limit: int = 6) -> list[str]:
    points: list[str] = []
    in_points = False
    for raw in content.splitlines():
        line = raw.strip()
        if line == "关键要点：":
            in_points = True
            continue
        if in_points:
            match = re.match(r"^\d+\.\s*(.+)$", line)
            if match:
                point = match.group(1).strip()
                if point and point not in points:
                    points.append(point)
        if len(points) >= limit:
            break
    return points


def build_source_excerpt(lines: list[str], limit: int = 1200) -> str:
    cleaned = [line.strip() for line in lines if line.strip() and not is_noise_line(line.strip(), "")]
    text = "\n".join(cleaned)
    if len(text) <= limit:
        return text
    cut = text[:limit]
    boundary = max(cut.rfind("。"), cut.rfind("；"), cut.rfind("\n"))
    if boundary >= int(limit * 0.65):
        cut = cut[:boundary + 1]
    return cut.rstrip() + "……"


def classify_importance(difficulty: int, title: str, keywords: list[str]) -> tuple[str, int]:
    if difficulty >= 70 or any(term in title for term in ("文艺复兴", "印象主义", "石窟", "山水", "书法", "建筑", "雕塑", "代表")):
        return "核心重点", 3
    if difficulty >= 50 or len(keywords) >= 5:
        return "重点", 2
    if difficulty < 32:
        return "拓展", 1
    return "基础", 1


def assign_ids_and_kps(parts: list[Part], book_kind: str) -> None:
    for part in parts:
        for chapter in part.chapters:
            if book_kind == "cn":
                chapter.unit_id = f"cn-p{part.number}-c{chapter.number}"
                chapter.modules = CN_MODULE_MAP.get((part.number, chapter.number), ["chinese-painting"])
            else:
                chapter.unit_id = f"w-c{chapter.number}"
                chapter.modules = WORLD_MODULE_MAP.get(chapter.number, ["art-history"])
            book_name = "中国美术简史" if book_kind == "cn" else "外国美术简史"
            for idx, sec in enumerate(chapter.sections, start=1):
                sec.kp_id = f"{chapter.unit_id}-s{idx}"
                summary, content, keywords, difficulty = summarize_section(sec.title, sec.lines, book_name)
                sec.summary = summary
                sec.content = content
                sec.keywords = keywords
                sec.difficulty = difficulty
                sec.key_points = extract_key_points(content)
                sec.source_excerpt = build_source_excerpt(sec.lines)
                sec.importance, sec.priority = classify_importance(difficulty, sec.title, keywords)
            if chapter.sections:
                first = chapter.sections[0].summary
                chapter.summary = f"本章共 {len(chapter.sections)} 节。{first}"
            else:
                chapter.summary = ""


def preview(parts: list[Part], book_kind: str) -> None:
    chapters = [c for p in parts for c in p.chapters]
    sections = [s for c in chapters for s in c.sections]
    print(f"\n==== {book_kind}: parts={len(parts)} chapters={len(chapters)} sections={len(sections)}")
    for c in chapters:
        print(f"{c.unit_id} | {c.title} | 节 {len(c.sections)} | 模块 {','.join(c.modules)}")
    avg_kp = sorted(s.difficulty for s in sections)
    if avg_kp:
        print("KP difficulty min/median/max:", avg_kp[0], avg_kp[len(avg_kp)//2], avg_kp[-1])
    for c in chapters[:2]:
        for sec in c.sections[:2]:
            print("\n---", c.title, "|", sec.title, "| 难度", sec.difficulty, "| 关键词", sec.keywords)
            print("SUMMARY:", sec.summary)
            print(sec.content[:900])


def load_parts(ocr_dir: Path) -> dict[str, list[Part]]:
    md_files = sorted(ocr_dir.glob("*.md"))
    cn_base = next((f for f in md_files if "中国美术简史" in f.name and "文字版" in f.name), None)
    cn_alt = next((f for f in md_files if "中国美术简史" in f.name and "文字版" not in f.name), None)
    world_base = next((f for f in md_files if "外国美术简史" in f.name and "彩插增订版" in f.name), None)
    world_alt = next((f for f in md_files if "外国美术简史" in f.name and "增订本" in f.name), None)
    missing = [name for name, f in [("中国美术简史（文字版）", cn_base), ("中国美术简史（对照版）", cn_alt), ("外国美术简史（彩插增订版）", world_base), ("外国美术简史（增订本对照）", world_alt)] if f is None]
    if missing:
        print("Missing OCR markdown files:", ", ".join(missing), file=sys.stderr)
        sys.exit(1)
    cn_parts = parse_cn(cn_base)
    world_parts = parse_world(world_base)
    assign_ids_and_kps(cn_parts, "cn")
    assign_ids_and_kps(world_parts, "world")
    return {
        "cn": cn_parts,
        "world": world_parts,
        "files": {"cn_base": str(cn_base), "cn_alt": str(cn_alt), "world_base": str(world_base), "world_alt": str(world_alt)},
    }



ALLOWED_EXAM_TYPES = {"daily", "postgraduate", "teacher_qualification", "teacher_recruitment"}


def strip_section_prefix(title: str) -> str:
    return re.sub(r"^第[一二三四五六七八九十]+节\s*", "", title).strip()


def make_caption(entry: dict) -> str:
    title = entry.get("title_cn") or entry.get("title_foreign") or entry.get("name") or ""
    artist = entry.get("artist_cn") or "佚名"
    parts = [f"{artist}《{title}》"]
    if entry.get("medium"):
        parts.append(entry["medium"])
    date = entry.get("date_text") or entry.get("era") or ""
    if date:
        parts.append(date)
    if entry.get("collection"):
        parts.append(entry["collection"] + "藏")
    return "，".join(parts)


def locate_chapters(parts: list[Part]) -> tuple[dict[str, tuple[Part, Chapter]], int, int]:
    by_id: dict[str, tuple[Part, Chapter]] = {}
    chapters = sections = 0
    for part in parts:
        for ch in part.chapters:
            by_id[ch.unit_id] = (part, ch)
            chapters += 1
            sections += len(ch.sections)
    return by_id, chapters, sections


def normalize_question_stem(text: str, image_count: int = 0) -> str:
    normalized = text.strip()
    replacements = ("如上图", "如下图", "如左图", "如右图", "上图", "下图", "左图", "右图")
    for old in replacements:
        normalized = normalized.replace(old, "如图")
    normalized = re.sub(r"如(?:上|下|左|右)图(?:所示)?", "如图", normalized)
    if image_count > 1:
        normalized = normalized.replace("如图所示", "如图一至图%d所示" % image_count)
    return normalized


def compact_fact(sec: Section, limit: int = 96) -> str:
    source = sec.key_points[0] if sec.key_points else sec.summary
    text = re.sub(r"\s+", "", source).strip("。")
    if len(text) > limit:
        text = shorten_sentence(text, limit).rstrip("，、；：") + "。"
    elif not text.endswith(("。", "！", "？")):
        text += "。"
    return text


def pick_distractors(current: str, pool: list[str], count: int) -> list[str]:
    result: list[str] = []
    for item in pool:
        if item and item != current and item not in result:
            result.append(item)
        if len(result) >= count:
            break
    return result


def generated_question(
    book_kind: str,
    qid: str,
    sec: Section,
    chapter: Chapter,
    chapter_map: dict[str, tuple[Part, Chapter]],
    kp_records: list[dict],
    style: str,
    serial: int,
) -> dict:
    del chapter_map
    fact = compact_fact(sec)
    other_records = [item for item in kp_records if item["id"] != sec.kp_id]
    same_unit = [item for item in other_records if item["unitId"] == chapter.unit_id]
    ordered = same_unit + [item for item in other_records if item not in same_unit]
    facts = pick_distractors(fact, [item["fact"] for item in ordered], 3)
    while len(facts) < 3:
        facts.append(f"该表述对应另一知识点的内容（{len(facts) + 1}）")
    exam_types = ["daily", "postgraduate", "teacher_qualification", "teacher_recruitment"]
    base_difficulty = 1 if sec.difficulty < 45 else 2 if sec.difficulty < 70 else 3
    difficulty_index = min(96, sec.difficulty + {"standard": 0, "advanced": 5, "hard": 10, "trap": 14}[style])
    locator = f"{chapter.title} · {sec.title}"
    if not chapter.part_title or chapter.part_title == "外国美术简史":
        full_locator = locator
    else:
        full_locator = f"{chapter.part_title} · {locator}"
    citation = {
        "unitId": chapter.unit_id,
        "locator": full_locator,
        "knowledgePointId": sec.kp_id,
    }
    if style == "trap":
        other = ordered[serial % len(ordered)]
        return {
            "id": qid,
            "type": "true_false",
            "stem": f"判断：“{strip_section_prefix(sec.title)}”主要对应“{strip_section_prefix(other['title'])}”的知识内容。",
            "options": [{"id": "o1", "text": "正确"}, {"id": "o2", "text": "错误"}],
            "answer": ["o2"],
            "difficulty": min(3, base_difficulty + 1),
            "difficultyIndex": difficulty_index,
            "examTypes": exam_types,
            "unitId": chapter.unit_id,
            "modules": chapter.modules,
            "knowledgePoints": [sec.kp_id],
            "variant": "trap",
            "explanation": [{
                "text": f"“{strip_section_prefix(sec.title)}”的知识重点是：{fact} 该表述不属于“{strip_section_prefix(other['title'])}”的核心内容。",
                "citations": [citation],
            }],
            "tip": "先确认题干中的主题名称，再核对知识点目录。",
        }
    if style == "advanced":
        correct_terms = [term for term in (sec.keywords[:2] if len(sec.keywords) >= 2 else [strip_section_prefix(sec.title), *sec.keywords]) if term]
        while len(correct_terms) < 2:
            correct_terms.append(f"{strip_section_prefix(sec.title)}要点{len(correct_terms) + 1}")
        distractor_terms: list[str] = []
        for item in ordered:
            for term in item["keywords"]:
                if term not in correct_terms and term not in distractor_terms:
                    distractor_terms.append(term)
                if len(distractor_terms) >= 3:
                    break
            if len(distractor_terms) >= 3:
                break
        texts = correct_terms[:2] + distractor_terms[:3]
        while len(texts) < 5:
            texts.append(f"无关概念{len(texts) + 1}")
        answer = ["o1", "o2"]
        return {
            "id": qid,
            "type": "multiple",
            "stem": f"关于“{strip_section_prefix(sec.title)}”，下列哪些关键词与该知识点直接相关？",
            "options": [{"id": f"o{i + 1}", "text": text} for i, text in enumerate(texts)],
            "answer": answer,
            "difficulty": min(3, max(2, base_difficulty)),
            "difficultyIndex": difficulty_index,
            "examTypes": exam_types,
            "unitId": chapter.unit_id,
            "modules": chapter.modules,
            "knowledgePoints": [sec.kp_id],
            "variant": "advanced",
            "explanation": [{
                "text": f"“{strip_section_prefix(sec.title)}”应围绕 {'、'.join(correct_terms[:2])} 等关键词记忆。{fact}",
                "citations": [citation],
            }],
            "tip": "多选题先锁定本节主题词，再排除其他知识点的术语。",
        }
    prompt = (
        f"关于“{strip_section_prefix(sec.title)}”，下列哪一项符合教材内容？"
        if style == "standard"
        else f"复习“{strip_section_prefix(sec.title)}”时，哪一项最能准确概括本节的核心内容？"
    )
    texts = facts[:]
    correct_index = serial % 4
    texts.insert(correct_index, fact)
    return {
        "id": qid,
        "type": "single",
        "stem": prompt,
        "options": [{"id": f"o{i + 1}", "text": text} for i, text in enumerate(texts[:4])],
        "answer": [f"o{correct_index + 1}"],
        "difficulty": min(3, base_difficulty + (1 if style == "hard" else 0)),
        "difficultyIndex": difficulty_index,
        "examTypes": exam_types,
        "unitId": chapter.unit_id,
        "modules": chapter.modules,
        "knowledgePoints": [sec.kp_id],
        "variant": style,
        "explanation": [{
            "text": f"{strip_section_prefix(sec.title)}的核心内容是：{fact} 其余选项属于其他知识点的表述。",
            "citations": [citation],
        }],
        "tip": "先定位章节与主题，再排除不属于本节的作品、概念或主张。",
    }


def build_package(book_kind: str, parts: list[Part], questions: list[dict], catalog: dict, variant: str) -> tuple[dict, set[str], dict]:
    is_cn = book_kind == "cn"
    book_id = "cn-art-brief" if is_cn else "world-art-brief"
    if is_cn:
        book = {
            "id": book_id,
            "title": "中国美术简史",
            "subtitle": "新修订本",
            "authors": ["中央美术学院美术史系中国美术史教研室 编著"],
            "publisher": "中国青年出版社",
            "year": "2010",
            "edition": "2010年6月第2版（2012年7月第18次印刷）",
            "isbn": "978-7-5006-4650-1",
            "category": "中国美术史",
            "description": "中央美术学院经典中国美术史教材（新修订本），按编—章—节梳理史前至近现代中国美术的发展脉络；书目包内置全章节 AI 整理知识点、难度指数与配套题库，解析逐条标注章节出处。",
            "cover": {"from": "#124C9C", "to": "#6FB4FF"},
            "version": "2.1.0",
            "updatedAt": CONTENT_UPDATED_AT,
        }
    else:
        book = {
            "id": book_id,
            "title": "外国美术简史",
            "subtitle": "彩插增订版",
            "authors": ["中央美术学院人文学院美术史系外国美术史教研室 编著"],
            "publisher": "中国青年出版社",
            "year": "2014",
            "edition": "彩插增订版（2014年）",
            "isbn": "978-7-5153-2416-6",
            "category": "外国美术史",
            "description": "中央美术学院经典外国美术史教材（彩插增订版），覆盖原始古代、中世纪、文艺复兴、17–18世纪、19世纪、20世纪及亚非拉美术；内置全章节 AI 整理知识点、难度指数与配套题库，解析逐条标注章节出处。",
            "cover": {"from": "#6A2348", "to": "#D78A5B"},
            "version": "2.1.0",
            "updatedAt": CONTENT_UPDATED_AT,
        }
    if variant == "asset":
        book["coverImage"] = f"asset://covers/{book_id}.jpg"
    else:
        book["coverImage"] = "cover.jpg"

    chapter_map, chapter_count, section_count = locate_chapters(parts)
    used_modules: OrderedDict[str, str] = OrderedDict()
    units = []
    knowledge_points = []
    kp_records: list[dict] = []
    section_to_kp: dict[tuple[str, int], str] = {}
    referenced_images: set[str] = set()
    for part in parts:
        for ch in part.chapters:
            for m in ch.modules:
                used_modules.setdefault(m, SHARED_MODULES.get(m, m))
            units.append({
                "id": ch.unit_id,
                "title": ch.title,
                "order": len(units) + 1,
                "part": "" if ch.part_title == "外国美术简史" else ch.part_title,
                "summary": ch.summary,
                "modules": ch.modules,
                "sections": [sec.title for sec in ch.sections],
            })
            for idx, sec in enumerate(ch.sections, start=1):
                kp_id = f"{ch.unit_id}-s{idx}"
                section_to_kp[(ch.unit_id, idx)] = kp_id
                for m in ch.modules:
                    used_modules.setdefault(m, SHARED_MODULES.get(m, m))
                knowledge_points.append({
                    "id": kp_id,
                    "title": strip_section_prefix(sec.title),
                    "unitId": ch.unit_id,
                    "summary": sec.summary,
                    "content": sec.content,
                    "keywords": sec.keywords,
                    "modules": ch.modules,
                    "difficultyIndex": sec.difficulty,
                    "path": [item for item in (ch.part_title if ch.part_title != "外国美术简史" else "", ch.title, sec.title) if item],
                    "importance": sec.importance,
                    "priority": sec.priority,
                    "keyPoints": sec.key_points,
                    "sourceExcerpt": sec.source_excerpt,
                    "relatedKnowledgePoints": [],
                })
                kp_records.append({
                    "id": kp_id,
                    "title": strip_section_prefix(sec.title),
                    "unitId": ch.unit_id,
                    "modules": set(ch.modules),
                    "keywords": set(sec.keywords),
                    "difficulty": sec.difficulty,
                    "fact": compact_fact(sec),
                    "part": part,
                    "chapter": ch,
                    "section": sec,
                })

    for record in kp_records:
        scored = []
        for candidate in kp_records:
            if candidate["id"] == record["id"]:
                continue
            score = 4 * len(record["modules"] & candidate["modules"])
            score += 2 * len(record["keywords"] & candidate["keywords"])
            score += 3 if record["unitId"] == candidate["unitId"] else 0
            score -= abs(record["difficulty"] - candidate["difficulty"]) / 30.0
            scored.append((score, candidate["id"]))
        related_ids = [item[1] for item in sorted(scored, key=lambda item: (-item[0], item[1]))[:4]]
        next(item for item in knowledge_points if item["id"] == record["id"])["relatedKnowledgePoints"] = related_ids

    out_questions = []
    seen_ids = set()
    for raw in questions:
        qid = raw.get("id", "").strip()
        if not qid or qid in seen_ids:
            raise ValueError(f"{book_kind}: invalid or duplicated question id: {qid}")
        seen_ids.add(qid)
        unit_id = raw.get("unit", "")
        if unit_id not in chapter_map:
            raise ValueError(f"{qid}: unknown unit {unit_id}")
        part, ch = chapter_map[unit_id]
        sec_indices = raw.get("sections") or []
        if not sec_indices:
            raise ValueError(f"{qid}: sections must not be empty")
        for si in sec_indices:
            if si < 1 or si > len(ch.sections):
                raise ValueError(f"{qid}: section {si} out of range for {unit_id}")
        qtype = raw.get("type")
        if qtype not in ("single", "multiple", "true_false"):
            raise ValueError(f"{qid}: bad type {qtype}")
        texts = raw.get("options") or []
        if not (2 <= len(texts) <= 8):
            raise ValueError(f"{qid}: options count invalid")
        ans_idx = raw.get("answer") or []
        if not ans_idx or any((not isinstance(i, int)) or i < 0 or i >= len(texts) for i in ans_idx):
            raise ValueError(f"{qid}: answer indices invalid")
        if qtype in ("single", "true_false") and len(ans_idx) != 1:
            raise ValueError(f"{qid}: single/true_false needs exactly one answer")
        if qtype == "multiple" and len(set(ans_idx)) < 2:
            raise ValueError(f"{qid}: multiple needs at least two answers")
        options = [{"id": f"o{i + 1}", "text": str(t).strip()} for i, t in enumerate(texts)]
        answer_ids = [f"o{i + 1}" for i in sorted(set(ans_idx))]
        exams = raw.get("examTypes") or []
        if not exams or any(e not in ALLOWED_EXAM_TYPES for e in exams):
            raise ValueError(f"{qid}: examTypes invalid: {exams}")
        difficulty = int(raw.get("difficulty", 2))
        if difficulty not in (1, 2, 3):
            raise ValueError(f"{qid}: difficulty must be 1..3")
        diff_index = int(raw.get("difficultyIndex", {1: 35, 2: 55, 3: 75}[difficulty]))
        if not (1 <= diff_index <= 100):
            raise ValueError(f"{qid}: difficultyIndex out of range")
        q_modules = raw.get("modules") or list(ch.modules)
        for m in q_modules:
            if m not in SHARED_MODULES:
                raise ValueError(f"{qid}: unknown module {m}")
            used_modules.setdefault(m, SHARED_MODULES[m])

        explanations = []
        for point in raw.get("explanation") or []:
            p_text = str(point.get("text", "")).strip()
            p_secs = point.get("sections") or sec_indices
            cits = []
            for si in p_secs:
                if si < 1 or si > len(ch.sections):
                    raise ValueError(f"{qid}: citation section {si} out of range")
                sec = ch.sections[si - 1]
                prefix = "" if (not ch.part_title or ch.part_title == "外国美术简史") else ch.part_title + " · "
                locator = f"{prefix}{ch.title} · {sec.title}"
                cits.append({"unitId": unit_id, "locator": locator, "knowledgePointId": section_to_kp[(unit_id, si)]})
            if not p_text or not cits:
                raise ValueError(f"{qid}: explanation point missing text/citations")
            explanations.append({"text": p_text, "citations": cits})
        if not explanations:
            raise ValueError(f"{qid}: explanation required")

        kp_refs = []
        for si in sec_indices:
            kp = section_to_kp[(unit_id, si)]
            if kp not in kp_refs:
                kp_refs.append(kp)

        images = []
        slugs = raw.get("imageSlugs") or ([raw.get("imageSlug")] if raw.get("imageSlug") else [])
        for slug in slugs:
            if slug not in catalog:
                raise ValueError(f"{qid}: image slug not in catalog: {slug}")
            entry = catalog[slug]
            referenced_images.add(entry["file"])
            src = f"asset://artworks/{entry['file']}" if variant == "asset" else f"images/{entry['file']}"
            images.append({
                "src": src,
                "alt": entry.get("name") or f"{entry.get('artist_cn', '')}《{entry.get('title_cn', '')}》",
                "caption": make_caption(entry),
                "credit": entry.get("license") or entry.get("rights") or "",
                "sourceUrl": entry.get("source_url") or "",
            })
        stem = normalize_question_stem(raw["stem"], len(images))
        item_variant = raw.get("variant") or ("standard" if difficulty == 1 else "advanced" if difficulty == 2 else "trap")
        q_obj = {
            "id": qid,
            "type": qtype,
            "stem": stem,
            "options": options,
            "answer": answer_ids,
            "difficulty": difficulty,
            "difficultyIndex": diff_index,
            "examTypes": exams,
            "unitId": unit_id,
            "modules": q_modules,
            "knowledgePoints": kp_refs,
            "explanation": explanations,
            "variant": item_variant,
        }
        if images:
            q_obj["image"] = images[0]
            if len(images) > 1:
                q_obj["images"] = images
        if raw.get("tip"):
            q_obj["tip"] = raw["tip"].strip()
        out_questions.append(q_obj)

    existing_variants: dict[str, set[str]] = {}
    for question in out_questions:
        for kp_id in question.get("knowledgePoints", []):
            existing_variants.setdefault(kp_id, set()).add(question.get("variant", "standard"))

    serial = 1
    prefix = "cn" if book_kind == "cn" else "world"
    for record in kp_records:
        difficulty = record["difficulty"]
        required = (
            ["standard", "advanced"]
            if difficulty < 50
            else ["standard", "advanced", "trap"]
            if difficulty < 70
            else ["standard", "advanced", "hard", "trap"]
        )
        present = existing_variants.setdefault(record["id"], set())
        chapter = record["chapter"]
        section = record["section"]
        for style in required:
            if style in present:
                continue
            qid = f"{prefix}-auto-{serial:04d}"
            serial += 1
            out_questions.append(
                generated_question(
                    book_kind=book_kind,
                    qid=qid,
                    sec=section,
                    chapter=chapter,
                    chapter_map=chapter_map,
                    kp_records=kp_records,
                    style=style,
                    serial=serial,
                ),
            )
            present.add(style)

    module_list = [{"id": mid, "title": title} for mid, title in used_modules.items()]
    covered_kps = {kp for question in out_questions for kp in question.get("knowledgePoints", [])}
    missing_kps = [kp["id"] for kp in knowledge_points if kp["id"] not in covered_kps]
    if missing_kps:
        raise ValueError(f"{book_kind}: knowledge points without questions: {missing_kps}")
    for kp in knowledge_points:
        if not kp.get("keyPoints") or not kp.get("sourceExcerpt") or not kp.get("relatedKnowledgePoints"):
            raise ValueError(f"{book_kind}: incomplete knowledge point detail: {kp['id']}")
    for question in out_questions:
        if re.search(r"(上图|下图|左图|右图)", question.get("stem", "")):
            raise ValueError(f"{book_kind}: forbidden image wording in {question['id']}")
    package = {
        "schema": "arthistory.book-package/1",
        "book": book,
        "modules": module_list,
        "units": units,
        "knowledgePoints": knowledge_points,
        "questions": out_questions,
    }
    stats = {
        "bookId": book_id,
        "units": chapter_count,
        "sections": section_count,
        "knowledgePoints": len(knowledge_points),
        "questions": len(out_questions),
        "images": len(referenced_images),
        "modules": len(module_list),
        "avgQuestionDifficulty": round(sum(q["difficultyIndex"] for q in out_questions) / max(1, len(out_questions))),
    }
    return package, referenced_images, stats


def _find_font(custom: str | None) -> str | None:
    candidates = [custom] if custom else []
    candidates += [
        "C:/Windows/Fonts/msyhbd.ttc",
        "C:/Windows/Fonts/msyh.ttc",
        "C:/Windows/Fonts/simhei.ttf",
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc",
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
    ]
    for c in candidates:
        if c and Path(c).is_file():
            return c
    return None


def make_cover(title: str, subtitle: str, authors: str, publisher: str, year: str, colors: tuple[str, str], out_path: Path, font_path: str | None, series: str) -> None:
    from PIL import Image, ImageDraw, ImageFont

    w, h = 480, 640
    top = tuple(int(colors[0][i:i + 2], 16) for i in (1, 3, 5))
    bottom = tuple(int(colors[1][i:i + 2], 16) for i in (1, 3, 5))
    img = Image.new("RGB", (w, h), top)
    px = img.load()
    for y in range(h):
        t = y / (h - 1)
        # Smooth diagonal-ish blend.
        for x in range(w):
            k = min(1.0, max(0.0, t * 0.82 + (1 - x / w) * 0.18))
            px[x, y] = (
                int(top[0] * (1 - k) + bottom[0] * k),
                int(top[1] * (1 - k) + bottom[1] * k),
                int(top[2] * (1 - k) + bottom[2] * k),
            )
    draw = ImageDraw.Draw(img, "RGBA")
    # Decorative circles and frame.
    draw.ellipse((250, -150, 650, 250), fill=(255, 255, 255, 22))
    draw.ellipse((-160, 380, 260, 800), fill=(255, 255, 255, 16))
    draw.ellipse((300, 430, 520, 650), outline=(255, 255, 255, 45), width=3)
    draw.rounded_rectangle((26, 26, w - 26, h - 26), radius=26, outline=(255, 255, 255, 80), width=2)
    draw.rectangle((44, 52, 50, h - 52), fill=(255, 255, 255, 110))

    font_path = _find_font(font_path)
    def font(size: int) -> ImageFont.FreeTypeFont:
        if font_path:
            try:
                return ImageFont.truetype(font_path, size)
            except Exception:
                pass
        return ImageFont.load_default()

    f_series = font(20)
    f_title = font(64)
    f_sub = font(26)
    f_body = font(21)
    f_pub = font(19)

    draw.text((70, 62), "ART HISTORY · " + series, font=f_series, fill=(255, 255, 255, 210))
    # Title wrap (4 characters per line for large titles).
    y = 130
    title_lines = [title[i:i + 4] for i in range(0, len(title), 4)]
    for line in title_lines:
        draw.text((68, y), line, font=f_title, fill=(255, 255, 255, 255))
        y += 80
    y += 6
    draw.text((72, y), subtitle, font=f_sub, fill=(255, 255, 255, 225))
    y += 56
    draw.line((72, y, 190, y), fill=(255, 255, 255, 170), width=3)

    # Bottom metadata block (wrap long author lines so they stay inside the frame).
    by = h - 198
    author_lines = [authors[i:i + 13] for i in range(0, len(authors), 13)][:2]
    for line in author_lines:
        draw.text((72, by), line, font=f_body, fill=(255, 255, 255, 235))
        by += 31
    draw.text((72, by + 4), publisher, font=f_pub, fill=(255, 255, 255, 200))
    draw.text((72, by + 36), year + " · 书目包", font=f_pub, fill=(255, 255, 255, 170))
    out_path.parent.mkdir(parents=True, exist_ok=True)
    img.save(out_path, "JPEG", quality=82, optimize=True, progressive=True)


def write_repo_readme(repo_out: Path, index: dict) -> None:
    lines = [
        "# Art-Books",
        "",
        "艺术史刷题（ArtHistoryQuiz）的私有规范化书目仓库。每个书目包含：",
        "",
        "- `book-package.json`：`arthistory.book-package/1` 规范的书目包（目录、知识点、题目、答案与逐条引用）",
        "- `cover.jpg`：书目封面",
        "- `images/`：随书目打包的压缩配图（最长边 1280px，JPEG q80）",
        "",
        "## 目录结构",
        "",
        "```text",
        "index.json                                  # 分类与书目索引（App 在线书库读取）",
        "books/<category>/<book-id>/book-package.json",
        "books/<category>/<book-id>/cover.jpg",
        "books/<category>/<book-id>/images/*.jpg",
        "docs/                                       # 书目包规范与知识点提取流程",
        "```",
        "",
        "## 当前收录",
        "",
    ]
    for cat in index["categories"]:
        lines.append(f"### {cat['title']}（`{cat['id']}`）")
        lines.append("")
        for b in cat["books"]:
            lines.append(f"- **《{b['title']}》{b.get('subtitle', '')}** — {b.get('authorsText', '')}，{b.get('publisher', '')} {b.get('year', '')}；"
                         f"{b['questionCount']} 题 / {b['knowledgePointCount']} 个知识点 / {b['unitCount']} 章；包路径 `{b['packagePath']}`")
        lines.append("")
    lines += [
        "## 发布与更新",
        "",
        "1. 使用 `tools/build_art_books.py` 生成/校验书目包后，将对应目录提交到 `books/<category>/<book-id>/`。",
        "2. 更新 `index.json` 中该书的版本号、题量、知识点数量与难度指数。",
        "3. 答案以不透明的选项 ID 存储，App 每次作答都会重新打乱选项显示顺序；请勿把选项字母写进题干或答案。",
        "4. 新增书籍前请阅读 `docs/book-package-format.md` 与 `docs/KNOWLEDGE_EXTRACTION_WORKFLOW.md`。",
        "",
    ]
    (repo_out / "README.md").write_text("\n".join(lines), encoding="utf-8")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--ocr-dir", required=True)
    parser.add_argument("--preview", action="store_true")
    parser.add_argument("--out-assets", default=str(ROOT / "app/src/main/assets"))
    parser.add_argument("--repo-out", default="")
    parser.add_argument("--question-bank", default=str(ROOT / "tools/question_bank"))
    parser.add_argument("--artworks-catalog", default=str(ROOT / "tools/artworks_catalog.json"))
    parser.add_argument("--font", default=None)
    parser.add_argument("--only", choices=["cn", "world", "all"], default="all")
    args = parser.parse_args()

    data = load_parts(Path(args.ocr_dir))
    if args.preview:
        if args.only in ("cn", "all"):
            preview(data["cn"], "cn")
        if args.only in ("world", "all"):
            preview(data["world"], "world")
        return

    catalog_list = json.loads(Path(args.artworks_catalog).read_text(encoding="utf-8"))
    catalog = {item["slug"]: item for item in catalog_list}
    qdir = Path(args.question_bank)
    assets_dir = Path(args.out_assets)
    repo_out = Path(args.repo_out) if args.repo_out else None
    if repo_out:
        repo_out.mkdir(parents=True, exist_ok=True)

    covers_dir = assets_dir / "covers"
    covers_dir.mkdir(parents=True, exist_ok=True)
    default_dir = assets_dir / "default-bank"
    if args.only == "all":
        default_dir.mkdir(parents=True, exist_ok=True)
        for old in default_dir.glob("*.json"):
            old.unlink()

    kits = {
        "cn": {"category": "chinese-art-history", "category_title": "中国美术史", "category_desc": "中国美术通史、断代史与专题书目", "file": "01-cn-art-brief.json"},
        "world": {"category": "world-art-history", "category_title": "外国美术史", "category_desc": "外国美术通史、国别史与专题书目", "file": "02-world-art-brief.json"},
    }
    index_categories: dict[str, dict] = {}
    all_stats = []
    for kind in ("cn", "world"):
        if args.only != "all" and args.only != kind:
            continue
        q_path = qdir / f"{kind}.json"
        if not q_path.is_file():
            print(f"Question bank missing: {q_path}", file=sys.stderr)
            sys.exit(1)
        questions = json.loads(q_path.read_text(encoding="utf-8"))
        builtin_pkg, ref_images, stats = build_package(kind, data[kind], questions, catalog, variant="asset")
        repo_pkg, _, _ = build_package(kind, data[kind], questions, catalog, variant="repo")
        book = builtin_pkg["book"]
        book_id = book["id"]
        # Cover image for app assets and repo.
        cover_colors = (book["cover"]["from"], book["cover"]["to"])
        make_cover(book["title"], book["subtitle"], book["authors"][0], book["publisher"], book["year"], cover_colors,
                   covers_dir / f"{book_id}.jpg", args.font,
                   "CHINESE ART" if kind == "cn" else "WORLD ART")
        (default_dir / kits[kind]["file"]).write_text(json.dumps(builtin_pkg, ensure_ascii=False, indent=2), encoding="utf-8")

        if repo_out:
            cat = kits[kind]["category"]
            book_dir = repo_out / "books" / cat / book_id
            img_dir = book_dir / "images"
            if book_dir.exists():
                shutil.rmtree(book_dir)
            img_dir.mkdir(parents=True, exist_ok=True)
            shutil.copy2(covers_dir / f"{book_id}.jpg", book_dir / "cover.jpg")
            for img in sorted(ref_images):
                src_img = assets_dir / "artworks" / img
                if not src_img.is_file():
                    raise FileNotFoundError(f"missing built-in artwork {src_img}")
                shutil.copy2(src_img, img_dir / img)
            (book_dir / "book-package.json").write_text(json.dumps(repo_pkg, ensure_ascii=False, indent=2), encoding="utf-8")
            cat_entry = index_categories.setdefault(cat, {
                "id": cat,
                "title": kits[kind]["category_title"],
                "description": kits[kind]["category_desc"],
                "books": [],
            })
            cat_entry["books"].append({
                "id": book_id,
                "title": book["title"],
                "subtitle": book["subtitle"],
                "authors": book["authors"],
                "authorsText": book["authors"][0],
                "publisher": book["publisher"],
                "year": book["year"],
                "isbn": book["isbn"],
                "description": book["description"],
                "cover": f"books/{cat}/{book_id}/cover.jpg",
                "packagePath": f"books/{cat}/{book_id}/book-package.json",
                "version": book["version"],
                "updatedAt": book["updatedAt"],
                "questionCount": stats["questions"],
                "knowledgePointCount": stats["knowledgePoints"],
                "unitCount": stats["units"],
                "moduleCount": stats["modules"],
                "difficultyIndex": stats["avgQuestionDifficulty"],
                "knowledgePoints": [kp["title"] for kp in builtin_pkg["knowledgePoints"]],
            })
        all_stats.append(stats)
        print(f"[built] {book_id}: units={stats['units']} sections={stats['sections']} kps={stats['knowledgePoints']} "
              f"questions={stats['questions']} images={stats['images']} modules={stats['modules']} avgQDiff={stats['avgQuestionDifficulty']}")
        # Coverage sanity check: every chapter has at least one question.
        covered_units = {q["unitId"] for q in builtin_pkg["questions"]}
        missing_units = [u["id"] + " " + u["title"] for u in builtin_pkg["units"] if u["id"] not in covered_units]
        if missing_units:
            print("  WARNING chapters without questions:", missing_units)
        empty_sections = [s for p in data[kind] for c in p.chapters for s in c.sections if not s.summary or not s.content]
        if empty_sections:
            print("  WARNING sections with empty summaries:", len(empty_sections))

    if repo_out:
        index = {
            "schema": "arthistory.art-books-index/1",
            "repo": "iop666/Art-Books",
            "branch": "main",
            "updatedAt": CONTENT_UPDATED_AT,
            "categories": list(index_categories.values()),
        }
        (repo_out / "index.json").write_text(json.dumps(index, ensure_ascii=False, indent=2), encoding="utf-8")
        write_repo_readme(repo_out, index)
        docs_dir = repo_out / "docs"
        docs_dir.mkdir(exist_ok=True)
        for doc_name in ("book-package-format.md", "KNOWLEDGE_EXTRACTION_WORKFLOW.md"):
            src_doc = ROOT / "docs" / doc_name
            if src_doc.is_file():
                shutil.copy2(src_doc, docs_dir / doc_name)
        print(f"[repo] index.json + books written to {repo_out}")

    # Cross-book module report.
    if repo_out:
        print("[summary]", json.dumps(all_stats, ensure_ascii=False))


if __name__ == "__main__":
    main()
