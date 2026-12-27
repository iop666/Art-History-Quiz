package com.arthistoryquiz.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.QuestionImage
import com.arthistoryquiz.app.data.model.displayTitle
import com.arthistoryquiz.app.ui.theme.ArtType

@Composable
fun BookCoverArt(
    book: Book,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    compact: Boolean = false,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val from = Color(book.colorFrom)
    val to = Color(book.colorTo)
    val coverBrush = remember(from, to) { Brush.linearGradient(listOf(from, to)) }
    val cover = book.coverImage
    Box(
        modifier = modifier
            .clip(shape)
            .background(coverBrush),
    ) {
        if (!cover.isNullOrBlank()) {
            ArtworkImage(
                bookId = book.id,
                image = QuestionImage(src = cover, alt = book.displayTitle + "封面"),
                modifier = Modifier.matchParentSize(),
                shape = shape,
                contentScale = ContentScale.Crop,
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(color = Color.White.copy(alpha = 0.14f), radius = w * 0.62f, center = Offset(w * 0.95f, h * 0.12f))
                drawCircle(color = Color.White.copy(alpha = 0.08f), radius = w * 0.45f, center = Offset(w * 0.10f, h * 0.95f))
                drawLine(
                    color = Color.White.copy(alpha = 0.22f),
                    start = Offset(w * 0.16f, h * 0.14f),
                    end = Offset(w * 0.16f, h * 0.86f),
                    strokeWidth = 1.5.dp.toPx(),
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.22f),
                    start = Offset(w * 0.80f, h * 0.16f),
                    end = Offset(w * 0.80f, h * 0.84f),
                    strokeWidth = 1.5.dp.toPx(),
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(if (compact) 8.dp else 12.dp),
            ) {
                Text(
                    text = book.displayTitle.take(1),
                    style = ArtType.Title2.copy(
                        fontSize = if (compact) 20.sp else 28.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                )
                if (!compact) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = book.subtitle.ifBlank { "书目" }.take(5),
                        style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
