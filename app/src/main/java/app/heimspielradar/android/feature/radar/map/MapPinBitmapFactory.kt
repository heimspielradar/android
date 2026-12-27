package app.heimspielradar.android.feature.radar.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders high-DPI native Android Canvas bitmaps matching the HeimspielRadar web map pins
 * (`getBasketballPinSvg`, `getBasketballPinHtml`, `getClusterBadgeHtml`).
 */
object MapPinBitmapFactory {

    fun pinImageId(
        hasTopMatch: Boolean,
        hasFollowedTeam: Boolean,
        matchCount: Int,
    ): String {
        val countKey = if (matchCount <= 1) 1 else matchCount.coerceAtMost(99)
        return "hr_pin_${if (hasTopMatch) 1 else 0}_${if (hasFollowedTeam) 1 else 0}_$countKey"
    }

    const val CLUSTER_IMAGE_ID: String = "hr_cluster_orange"

    /**
     * Renders a teardrop basketball pin (or golden Top-Match star pin) with optional
     * followed-team halo and top-right match-count / marathon (`🔥 N`) badge.
     */
    fun createVenuePinBitmap(
        density: Float,
        hasTopMatch: Boolean,
        hasFollowedTeam: Boolean,
        matchCount: Int,
    ): Bitmap {
        val scale = density.coerceIn(2f, 3.5f)
        // Extra padding around the 36x42 base pin for glow halo and top-right badge
        val padLeft = 10f * scale
        val padTop = 10f * scale
        val padRight = 16f * scale
        val padBottom = 6f * scale
        val pinW = 36f * scale
        val pinH = 42f * scale

        val width = (padLeft + pinW + padRight).toInt()
        val height = (padTop + pinH + padBottom).toInt()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        canvas.save()
        canvas.translate(padLeft, padTop)

        val s = scale // 1 SVG unit == 1dp * scale
        val cx = 18f * s
        val cy = 18f * s

        // 1. Optional glow / followed-team halo behind pin head
        if (hasTopMatch || hasFollowedTeam) {
            val haloColor = if (hasTopMatch) Color.parseColor("#F59E0B") else Color.parseColor("#3B82F6")
            val haloFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = haloColor
                alpha = 58
            }
            val haloStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = if (hasTopMatch) Color.parseColor("#FBBF24") else Color.parseColor("#60A5FA")
                strokeWidth = 2f * s
            }
            canvas.drawCircle(cx, cy, 21f * s, haloFill)
            canvas.drawCircle(cx, cy, 21f * s, haloStroke)
        }

        // 2. Subtle drop shadow under pin tip
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(55, 0, 0, 0)
        }
        canvas.drawOval(
            RectF(10f * s, 39.5f * s, 26f * s, 43.5f * s),
            shadowPaint,
        )

        // 3. Teardrop pin path (matches SVG viewBox 0 0 36 42)
        val pinPath = Path().apply {
            moveTo(18f * s, 0f)
            cubicTo(8.06f * s, 0f, 0f, 8.06f * s, 0f, 18f * s)
            cubicTo(0f, 28.5f * s, 18f * s, 42f * s, 18f * s, 42f * s)
            cubicTo(18f * s, 42f * s, 36f * s, 28.5f * s, 36f * s, 18f * s)
            cubicTo(36f * s, 8.06f * s, 27.94f * s, 0f, 18f * s, 0f)
            close()
        }

        val pinFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = if (hasTopMatch) Color.parseColor("#F59E0B") else Color.parseColor("#0F172A")
        }
        canvas.drawPath(pinPath, pinFillPaint)

        val pinStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = if (hasTopMatch) Color.parseColor("#FEF3C7") else Color.WHITE
            strokeWidth = 1.6f * s
        }
        canvas.drawPath(pinPath, pinStrokePaint)

        // 4. Inner emblem (Top-Match golden star vs orange basketball with seams)
        if (hasTopMatch) {
            val outerCircle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.parseColor("#FFFBEB")
            }
            val innerCircle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.parseColor("#FBBF24")
            }
            val innerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = Color.parseColor("#78350F")
                strokeWidth = 0.9f * s
            }
            canvas.drawCircle(cx, cy, 11f * s, outerCircle)
            canvas.drawCircle(cx, cy, 9.5f * s, innerCircle)
            canvas.drawCircle(cx, cy, 9.5f * s, innerStroke)

            // 5-pointed star
            val starPath = Path()
            val outerR = 7.2f * s
            val innerR = 3.1f * s
            for (i in 0 until 10) {
                val angleRad = Math.toRadians((-90.0 + i * 36.0))
                val r = if (i % 2 == 0) outerR else innerR
                val px = cx + (r * cos(angleRad)).toFloat()
                val py = cy + (r * sin(angleRad)).toFloat()
                if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
            }
            starPath.close()
            val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.parseColor("#78350F")
            }
            canvas.drawPath(starPath, starPaint)
        } else {
            // White ring + orange basketball + dark seams
            val whiteRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.WHITE
            }
            val ballFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.parseColor("#F97316")
            }
            val seamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = Color.parseColor("#0F172A")
                strokeWidth = 0.95f * s
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawCircle(cx, cy, 11f * s, whiteRing)
            canvas.drawCircle(cx, cy, 9.5f * s, ballFill)
            canvas.drawCircle(cx, cy, 9.5f * s, seamPaint)

            // Vertical & horizontal seams
            canvas.drawLine(18f * s, 8.5f * s, 18f * s, 27.5f * s, seamPaint)
            canvas.drawLine(8.5f * s, 18f * s, 27.5f * s, 18f * s, seamPaint)

            // Left & right curved seams
            val leftArc = Path().apply {
                moveTo(11.3f * s, 11.3f * s)
                cubicTo(15.3f * s, 14.7f * s, 15.3f * s, 21.3f * s, 11.3f * s, 24.7f * s)
            }
            val rightArc = Path().apply {
                moveTo(24.7f * s, 11.3f * s)
                cubicTo(20.7f * s, 14.7f * s, 20.7f * s, 21.3f * s, 24.7f * s, 24.7f * s)
            }
            canvas.drawPath(leftArc, seamPaint)
            canvas.drawPath(rightArc, seamPaint)
        }

        // 5. Optional top-right match count / marathon badge
        if (matchCount >= 2) {
            val isMarathon = matchCount >= 3
            val label = if (isMarathon) "\uD83D\uDD25$matchCount" else matchCount.toString()
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 10f * s
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val textWidth = textPaint.measureText(label)
            val badgeH = 18f * s
            val badgeW = maxOf(badgeH, textWidth + 9f * s)
            val badgeCx = 33f * s
            val badgeCy = 4f * s
            val rect = RectF(
                badgeCx - badgeW / 2f,
                badgeCy - badgeH / 2f,
                badgeCx + badgeW / 2f,
                badgeCy + badgeH / 2f,
            )

            val badgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                if (isMarathon) {
                    shader = LinearGradient(
                        rect.left,
                        rect.top,
                        rect.right,
                        rect.bottom,
                        Color.parseColor("#EA580C"),
                        Color.parseColor("#DC2626"),
                        Shader.TileMode.CLAMP,
                    )
                } else {
                    color = Color.parseColor("#0F172A")
                }
            }
            val badgeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = Color.WHITE
                strokeWidth = 1.8f * s
            }
            val radius = badgeH / 2f
            canvas.drawRoundRect(rect, radius, radius, badgeFill)
            canvas.drawRoundRect(rect, radius, radius, badgeStroke)

            val fm = textPaint.fontMetrics
            val textY = rect.centerY() - (fm.ascent + fm.descent) / 2f
            canvas.drawText(label, rect.centerX(), textY, textPaint)
        }

        canvas.restore()
        return bitmap
    }

    /**
     * Renders the orange gradient cluster badge circle matching `getClusterBadgeHtml`.
     */
    fun createClusterBadgeBitmap(density: Float): Bitmap {
        val scale = density.coerceIn(2f, 3.5f)
        val sizePx = (52f * scale).toInt()
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val radius = 21f * scale

        // Shadow ring
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(65, 234, 88, 12)
        }
        canvas.drawCircle(cx, cy + 1.5f * scale, radius + 1.5f * scale, shadowPaint)

        // Orange gradient fill
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                cx - radius,
                cy - radius,
                cx + radius,
                cy + radius,
                Color.parseColor("#F97316"),
                Color.parseColor("#EA580C"),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(cx, cy, radius, fillPaint)

        // Crisp white border
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
            strokeWidth = 2.8f * scale
        }
        canvas.drawCircle(cx, cy, radius, strokePaint)

        return bitmap
    }
}
