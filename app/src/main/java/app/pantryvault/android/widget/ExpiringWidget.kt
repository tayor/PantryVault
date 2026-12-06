package app.pantryvault.android.widget

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.pantryvault.android.MainActivity
import app.pantryvault.android.data.db.PantryDatabase
import app.pantryvault.android.data.model.BatchWithProduct
import app.pantryvault.android.domain.FreshnessCalculator
import app.pantryvault.android.domain.FreshnessLevel
import app.pantryvault.android.domain.PantryRepository

class ExpiringWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExpiringWidget()
}

object ExpiringWidgetUpdater {
    suspend fun refreshAll(context: Context) {
        try {
            ExpiringWidget().updateAll(context.applicationContext)
        } catch (_: Exception) {
            // Safe no-op in unit tests or when no widget instances are placed
        }
    }
}

val PARAM_BATCH_ID = ActionParameters.Key<Long>("batch_id")
val PARAM_PRODUCT_NAME = ActionParameters.Key<String>("product_name")

class ConsumeBatchActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val batchId = parameters[PARAM_BATCH_ID] ?: return
        val productName = parameters[PARAM_PRODUCT_NAME] ?: "Item"
        val db = PantryDatabase.getInstance(context.applicationContext)
        val repo = PantryRepository(context.applicationContext, db.pantryDao())
        repo.consumeOneUnitOrFinish(batchId)
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context.applicationContext, "Consumed $productName", Toast.LENGTH_SHORT).show()
        }
    }
}

class ExpiringWidget : GlanceAppWidget() {

    companion object {
        private val COMPACT = DpSize(130.dp, 110.dp)
        private val MEDIUM = DpSize(250.dp, 110.dp)
        private val LARGE = DpSize(250.dp, 200.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(COMPACT, MEDIUM, LARGE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = PantryDatabase.getInstance(context.applicationContext)
        val today = FreshnessCalculator.todayEpochDay()
        val expiringBatches = db.pantryDao().getExpiringBatchesUpTo(today + 3L)

        provideContent {
            GlanceTheme {
                WidgetContent(
                    context = context,
                    batches = expiringBatches,
                    todayEpochDay = today,
                )
            }
        }
    }

    @Composable
    private fun WidgetContent(
        context: Context,
        batches: List<BatchWithProduct>,
        todayEpochDay: Long,
    ) {
        val size = LocalSize.current
        val isCompact = size.width < 220.dp
        val isLarge = size.height >= 190.dp

        val scanIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_SCAN)
        }
        val cookIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_COOK_RESCUE)
        }
        val viewIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_DESTINATION, MainActivity.DEST_EXPIRING)
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.widgetBackground)
                .cornerRadius(16.dp)
                .padding(12.dp),
        ) {
            // Header
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isCompact) "Expiring (3d)" else "Expiring 3d (${batches.size})",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = if (isCompact) 13.sp else 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity(viewIntent)),
                )
                if (isCompact) {
                    WidgetActionPill(
                        label = "+",
                        onClickIntent = scanIntent,
                    )
                } else {
                    WidgetActionPill(label = "Scan", onClickIntent = scanIntent)
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    WidgetActionPill(
                        label = if (isLarge) "Cook" else "View",
                        onClickIntent = if (isLarge) cookIntent else viewIntent,
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(8.dp))

            if (batches.isEmpty()) {
                Column(
                    modifier = GlanceModifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "All clear! Nothing expiring in 3 days.",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 12.sp,
                        ),
                    )
                    Spacer(modifier = GlanceModifier.height(8.dp))
                    WidgetActionPill(label = "Scan Item", onClickIntent = scanIntent)
                }
            } else if (isCompact) {
                val visible = batches.take(2)
                visible.forEach { bwp ->
                    CompactRow(bwp, todayEpochDay, viewIntent)
                    Spacer(modifier = GlanceModifier.height(4.dp))
                }
                if (batches.size > 2) {
                    Text(
                        text = "+${batches.size - 2} more",
                        style = TextStyle(
                            color = GlanceTheme.colors.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        modifier = GlanceModifier.clickable(actionStartActivity(viewIntent)),
                    )
                }
            } else {
                LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                    items(batches, itemId = { it.batch.id }) { bwp ->
                        Column {
                            StandardRow(bwp, todayEpochDay, viewIntent)
                            Spacer(modifier = GlanceModifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun WidgetActionPill(label: String, onClickIntent: Intent) {
        Box(
            modifier = GlanceModifier
                .background(GlanceTheme.colors.primaryContainer)
                .cornerRadius(10.dp)
                .clickable(actionStartActivity(onClickIntent))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = TextStyle(
                    color = GlanceTheme.colors.onPrimaryContainer,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }

    @Composable
    private fun CompactRow(
        bwp: BatchWithProduct,
        todayEpochDay: Long,
        viewIntent: Intent,
    ) {
        val freshness = FreshnessCalculator.evaluate(bwp.batch.expirationEpochDay, todayEpochDay)
        val marker = when (freshness.level) {
            FreshnessLevel.EXPIRED, FreshnessLevel.CRITICAL -> "!"
            else -> "•"
        }
        val markerColor = when (freshness.level) {
            FreshnessLevel.EXPIRED, FreshnessLevel.CRITICAL -> GlanceTheme.colors.error
            else -> GlanceTheme.colors.tertiary
        }
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .clickable(actionStartActivity(viewIntent))
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = marker,
                style = TextStyle(color = markerColor, fontSize = 12.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            Text(
                text = bwp.product.name,
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            Text(
                text = freshness.shortBadgeText,
                style = TextStyle(color = markerColor, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
        }
    }

    @Composable
    private fun StandardRow(
        bwp: BatchWithProduct,
        todayEpochDay: Long,
        viewIntent: Intent,
    ) {
        val freshness = FreshnessCalculator.evaluate(bwp.batch.expirationEpochDay, todayEpochDay)
        val badgeColor = when (freshness.level) {
            FreshnessLevel.EXPIRED, FreshnessLevel.CRITICAL -> GlanceTheme.colors.error
            else -> GlanceTheme.colors.tertiary
        }
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(GlanceTheme.colors.surfaceVariant)
                .cornerRadius(10.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity(viewIntent)),
            ) {
                Text(
                    text = bwp.product.name,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = "${bwp.storageLocation.label} • ${FreshnessCalculator.formatQuantity(bwp.batch.quantityRemaining, bwp.batch.unit)}",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp,
                    ),
                    maxLines = 1,
                )
            }
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = freshness.shortBadgeText,
                style = TextStyle(
                    color = badgeColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            Box(
                modifier = GlanceModifier
                    .background(GlanceTheme.colors.secondaryContainer)
                    .cornerRadius(8.dp)
                    .clickable(
                        actionRunCallback<ConsumeBatchActionCallback>(
                            actionParametersOf(
                                PARAM_BATCH_ID to bwp.batch.id,
                                PARAM_PRODUCT_NAME to bwp.product.name,
                            ),
                        ),
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "✓",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSecondaryContainer,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }
    }
}
