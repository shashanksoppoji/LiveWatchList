package com.example.livewatchlist.presentation.watchlist

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.livewatchlist.R
import com.example.livewatchlist.domain.model.PriceDirection
import com.example.livewatchlist.presentation.theme.LiveWatchlistTheme
import com.example.livewatchlist.presentation.theme.MarketColors
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import androidx.compose.animation.Animatable as ColorAnimatable

private const val FLASH_IN_MS = 120
private const val FLASH_OUT_MS = 1_100
private const val CROSSFADE_MS = 280
private const val TINT_MS = 320
private const val DIGIT_FADE_MS = 180

@Composable
fun WatchlistRoute(viewModel: WatchlistViewModel = hiltViewModel()) {
    WatchlistScreen(
        pairs = viewModel.pairs,
        connection = viewModel.connection,
        row = viewModel::row,
    )
}

@Composable
fun WatchlistScreen(
    pairs: ImmutableList<PairUi>,
    connection: StateFlow<ConnectionUi>,
    row: (index: Int) -> StateFlow<QuoteRowUi>,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val isScrolled = remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { WatchlistTopBar(pairs.size, connection, isScrolled) },
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding = padding,
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header", contentType = "header") {
                ColumnHeader()
            }
            itemsIndexed(
                items = pairs,
                key = { _, pair -> pair.symbol },
                contentType = { _, _ -> "quote" },
            ) { index, pair ->
                QuoteRow(pair, row(index))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WatchlistTopBar(
    pairCount: Int,
    connectionFlow: StateFlow<ConnectionUi>,
    isScrolled: State<Boolean>,
) {
    val connection by connectionFlow.collectAsStateWithLifecycle()
    Column {
        TopAppBar(
            title = {
                Column {
                    Text(
                        stringResource(R.string.watchlist_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        pluralStringResource(R.plurals.watchlist_subtitle, pairCount, pairCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            actions = {
                ConnectionBadge(connection, Modifier.padding(end = 12.dp))
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = if (isScrolled.value) {
                    MaterialTheme.colorScheme.surfaceContainer
                } else {
                    MaterialTheme.colorScheme.background
                },
            ),
        )
        AnimatedVisibility(visible = connection.hasProblem) {
            ConnectionBanner(connection)
        }
    }
}

@Composable
fun QuoteRow(
    pair: PairUi,
    quoteFlow: StateFlow<QuoteRowUi>,
    modifier: Modifier = Modifier,
) {
    // Collect here, but only read the State inside the leaf composables via derivedStateOf.
    val quote = quoteFlow.collectAsStateWithLifecycle()
    val priceBase = MaterialTheme.colorScheme.onSurface
    val divider = MaterialTheme.colorScheme.outlineVariant
    val animator = remember { RowAnimator(quote.value.direction, priceBase) }

    LaunchedEffect(quote, animator) {
        var lastChangeId = quote.value.changeId
        snapshotFlow { quote.value }.collectLatest { next ->
            if (next.changeId != lastChangeId) {
                lastChangeId = next.changeId
                animator.play(next.direction)
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .drawWithCache {
                val upBrush = Brush.horizontalGradient(
                    listOf(Color.Transparent, MarketColors.Up.copy(alpha = 0.32f)),
                )
                val downBrush = Brush.horizontalGradient(
                    listOf(Color.Transparent, MarketColors.Down.copy(alpha = 0.32f)),
                )
                val accent = Size(3.dp.toPx(), size.height)
                val stroke = 0.5.dp.toPx()
                val dividerStart = 52.dp.toPx()
                onDrawBehind {
                    val upAlpha = animator.upFlash.value
                    val downAlpha = animator.downFlash.value
                    if (upAlpha > 0f) {
                        drawRect(upBrush, alpha = upAlpha)
                        drawRect(MarketColors.Up, size = accent, alpha = upAlpha)
                    }
                    if (downAlpha > 0f) {
                        drawRect(downBrush, alpha = downAlpha)
                        drawRect(MarketColors.Down, size = accent, alpha = downAlpha)
                    }
                    val y = size.height - stroke
                    drawLine(divider, Offset(dividerStart, y), Offset(size.width, y), stroke)
                }
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AssetAvatar(pair.baseAsset)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    pair.baseAsset,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "/${pair.quoteAsset}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 2.dp, bottom = 1.dp),
                )
            }
            RangeText(quote)
        }
        Column(horizontalAlignment = Alignment.End) {
            RollingPrice(quote, animator)
            ChangeChip(quote)
        }
        Spacer(Modifier.width(8.dp))
        DirectionArrow(animator)
    }
}

/** Animation state for a single row. Values are only read from draw / graphicsLayer. */
@Stable
private class RowAnimator(
    initial: PriceDirection,
    private val priceBase: Color,
) {
    val upFlash = Animatable(0f)
    val downFlash = Animatable(0f)
    val priceTint = ColorAnimatable(priceTintFor(initial))
    val arrowTint = ColorAnimatable(directionColor(initial))
    val arrowRotation = Animatable(if (initial == PriceDirection.DOWN) 180f else 0f)
    val arrowScale = Animatable(1f)
    val arrowAlpha = Animatable(if (initial == PriceDirection.UNCHANGED) 0.3f else 1f)

    val priceColor = ColorProducer { priceTint.value }

    private fun priceTintFor(direction: PriceDirection): Color =
        if (direction == PriceDirection.UNCHANGED) priceBase else directionColor(direction)

    suspend fun play(direction: PriceDirection) = coroutineScope {
        launch {
            priceTint.animateTo(priceTintFor(direction), tween(TINT_MS, easing = FastOutSlowInEasing))
        }
        if (direction == PriceDirection.UNCHANGED) return@coroutineScope

        val (active, other) = if (direction == PriceDirection.UP) {
            upFlash to downFlash
        } else {
            downFlash to upFlash
        }
        launch { other.animateTo(0f, tween(CROSSFADE_MS, easing = LinearOutSlowInEasing)) }
        launch {
            active.animateTo(1f, tween(FLASH_IN_MS, easing = FastOutSlowInEasing))
            active.animateTo(0f, tween(FLASH_OUT_MS, easing = LinearOutSlowInEasing))
        }
        launch {
            arrowTint.animateTo(directionColor(direction), tween(TINT_MS, easing = FastOutSlowInEasing))
        }
        launch { arrowAlpha.animateTo(1f, tween(TINT_MS)) }
        launch {
            arrowRotation.animateTo(
                targetValue = if (direction == PriceDirection.DOWN) 180f else 0f,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow),
            )
        }
        launch {
            arrowScale.animateTo(1.25f, tween(FLASH_IN_MS, easing = FastOutSlowInEasing))
            arrowScale.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow))
        }
    }
}

@Composable
private fun RollingPrice(quote: State<QuoteRowUi>, animator: RowAnimator) {
    val text by remember(quote) { derivedStateOf { quote.value.priceText } }
    val rising by remember(quote) { derivedStateOf { quote.value.direction != PriceDirection.DOWN } }
    val style = MaterialTheme.typography.titleSmall.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        fontFeatureSettings = "tnum",
    )
    Row(
        Modifier
            .drawBehind {
                val radius = CornerRadius(4.dp.toPx())
                val upAlpha = animator.upFlash.value
                val downAlpha = animator.downFlash.value
                if (upAlpha > 0f) {
                    drawRoundRect(MarketColors.Up, cornerRadius = radius, alpha = upAlpha * 0.22f)
                }
                if (downAlpha > 0f) {
                    drawRoundRect(MarketColors.Down, cornerRadius = radius, alpha = downAlpha * 0.22f)
                }
            }
            .padding(horizontal = 4.dp),
    ) {
        // Key from the right so decimals stay put when the integer part gains a digit.
        val length = text.length
        for (i in 0 until length) {
            key(length - i) {
                RollingChar(text[i], rising, style, animator.priceColor)
            }
        }
    }
}

@Composable
private fun RollingChar(
    char: Char,
    rising: Boolean,
    style: TextStyle,
    color: ColorProducer,
) {
    if (!char.isDigit()) {
        BasicText(char.toString(), style = style, color = color, maxLines = 1)
        return
    }
    AnimatedContent(
        targetState = char,
        transitionSpec = {
            val sign = if (rising) 1 else -1
            val slide = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
                visibilityThreshold = IntOffset.VisibilityThreshold,
            )
            (slideInVertically(slide) { it * sign } + fadeIn(tween(DIGIT_FADE_MS, delayMillis = 40))) togetherWith
                (slideOutVertically(slide) { -it * sign } + fadeOut(tween(DIGIT_FADE_MS))) using
                SizeTransform(clip = true)
        },
        label = "digit",
    ) { digit ->
        BasicText(digit.toString(), style = style, color = color, maxLines = 1)
    }
}

@Composable
private fun ChangeChip(quote: State<QuoteRowUi>) {
    val text by remember(quote) { derivedStateOf { quote.value.changeText } }
    val trend by remember(quote) { derivedStateOf { quote.value.trend24h } }
    val color = directionColor(trend)
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.Medium,
        color = color,
        maxLines = 1,
        modifier = Modifier
            .padding(top = 2.dp)
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

@Composable
private fun RangeText(quote: State<QuoteRowUi>) {
    val text by remember(quote) { derivedStateOf { quote.value.rangeText } }
    Text(
        text.ifEmpty { stringResource(R.string.watchlist_range_loading) },
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

@Composable
private fun DirectionArrow(animator: RowAnimator) {
    val description = stringResource(R.string.price_direction)
    Spacer(
        Modifier
            .size(10.dp)
            .semantics { contentDescription = description }
            .graphicsLayer {
                rotationZ = animator.arrowRotation.value
                scaleX = animator.arrowScale.value
                scaleY = animator.arrowScale.value
                alpha = animator.arrowAlpha.value
            }
            .drawWithCache {
                val path = Path().apply {
                    moveTo(size.width / 2f, 0f)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                onDrawBehind { drawPath(path, animator.arrowTint.value) }
            },
    )
}

@Composable
private fun AssetAvatar(asset: String) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            asset.take(4),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = if (asset.length > 3) 8.sp else 10.sp,
            ),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun ColumnHeader() {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val style = MaterialTheme.typography.labelSmall
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        Text(stringResource(R.string.watchlist_header_pair), style = style, color = color)
        Text(
            stringResource(R.string.watchlist_header_price),
            style = style,
            color = color,
            modifier = Modifier.padding(end = 18.dp),
        )
    }
}

@Composable
private fun ConnectionBadge(connection: ConnectionUi, modifier: Modifier = Modifier) {
    val color = statusColor(connection.status)
    val live = connection.status == ConnectionUi.Status.LIVE
    val pulse = rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulseAlpha",
    )
    val labelRes = when (connection.status) {
        ConnectionUi.Status.CONNECTING -> R.string.connection_connecting
        ConnectionUi.Status.LIVE -> R.string.connection_live
        ConnectionUi.Status.RECONNECTING -> R.string.connection_reconnecting
        ConnectionUi.Status.ERROR -> R.string.connection_offline
    }
    Row(
        modifier = modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .drawBehind { drawCircle(color, alpha = if (live) pulse.value else 1f) },
        )
        Spacer(Modifier.width(6.dp))
        Text(stringResource(labelRes), style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
private fun ConnectionBanner(connection: ConnectionUi) {
    val color = statusColor(connection.status)
    val text = when {
        connection.status == ConnectionUi.Status.ERROR -> {
            stringResource(
                R.string.connection_offline_detail,
                connection.reason.orEmpty(),
                connection.retryInSeconds,
            )
        }
        connection.reason != null -> {
            stringResource(
                R.string.connection_retry_with_reason,
                connection.attempt,
                connection.retryInSeconds,
                connection.reason,
            )
        }
        else -> {
            stringResource(R.string.connection_retry, connection.attempt, connection.retryInSeconds)
        }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        maxLines = 2,
        modifier = Modifier
            .fillMaxWidth()
            .background(color.copy(alpha = 0.10f))
            .padding(horizontal = 16.dp, vertical = 6.dp),
    )
}

private fun directionColor(direction: PriceDirection): Color = when (direction) {
    PriceDirection.UP -> MarketColors.Up
    PriceDirection.DOWN -> MarketColors.Down
    PriceDirection.UNCHANGED -> MarketColors.Neutral
}

private fun statusColor(status: ConnectionUi.Status): Color = when (status) {
    ConnectionUi.Status.LIVE -> MarketColors.Up
    ConnectionUi.Status.CONNECTING, ConnectionUi.Status.RECONNECTING -> MarketColors.Warning
    ConnectionUi.Status.ERROR -> MarketColors.Down
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0E11)
@Composable
private fun WatchlistScreenPreview() {
    val rows = listOf(
        QuoteRowUi(
            symbol = "BTCUSDT",
            baseAsset = "BTC",
            quoteAsset = "USDT",
            priceText = "97,412.35",
            changeText = "+2.14%",
            trend24h = PriceDirection.UP,
            rangeText = "L 95,100.00  ·  H 98,020.00",
            direction = PriceDirection.UP,
            changeId = 3,
        ),
        QuoteRowUi(
            symbol = "ETHUSDT",
            baseAsset = "ETH",
            quoteAsset = "USDT",
            priceText = "3,612.08",
            changeText = "-0.87%",
            trend24h = PriceDirection.DOWN,
            rangeText = "L 3,580.10  ·  H 3,701.44",
            direction = PriceDirection.DOWN,
            changeId = 5,
        ),
        QuoteRowUi(
            symbol = "DOGEUSDT",
            baseAsset = "DOGE",
            quoteAsset = "USDT",
            priceText = "0.38215",
            changeText = "—",
            trend24h = PriceDirection.UNCHANGED,
            rangeText = "",
            direction = PriceDirection.UNCHANGED,
            changeId = 0,
        ),
    )
    LiveWatchlistTheme {
        WatchlistScreen(
            pairs = rows.map { PairUi(it.symbol, it.baseAsset, it.quoteAsset) }.toImmutableList(),
            connection = MutableStateFlow(ConnectionUi(ConnectionUi.Status.LIVE)),
            row = { MutableStateFlow(rows[it]) },
        )
    }
}
