package com.example.domain

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.model.DietDay
import com.example.model.DietPlanRecord
import com.example.model.FoodCategory
import com.example.model.ShoppingListItem
import com.example.model.UserProfile
import kotlin.math.roundToInt

object ShoppingListAggregator {
    fun buildFromPlan(days: List<DietDay>): Map<FoodCategory, List<ShoppingListItem>> {
        val groupedByFood = linkedMapOf<String, MutableList<com.example.model.MealIngredient>>()
        days.forEach { day ->
            day.meals.forEach { meal ->
                meal.ingredients.forEach { ing ->
                    val key = ing.foodName.trim().lowercase()
                    groupedByFood.getOrPut(key) { mutableListOf() }.add(ing)
                }
            }
        }

        val items = groupedByFood.values.map { list ->
            val first = list.first()
            ShoppingListItem(
                foodName = first.foodName,
                category = FoodCategory.fromRaw(first.category),
                totalGrams = (list.sumOf { it.quantityGrams } * 10.0).roundToInt() / 10.0,
                estimatedCostInr = list.sumOf { it.estimatedCostInr }.roundToInt(),
                verified = list.all { it.verified }
            )
        }.sortedBy { it.foodName }

        return items.groupBy { it.category }.toSortedMap(compareBy { it.ordinal })
    }
}

object PdfPlanExporter {
    fun writeDietPlanPdf(
        context: Context,
        outputUri: Uri,
        profile: UserProfile,
        plan: DietPlanRecord
    ): Result<Unit> = runCatching {
        val days = plan.parsedDays()
        val shopping = ShoppingListAggregator.buildFromPlan(days)
        val document = PdfDocument()

        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f
        var pageNum = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = 48f

        val titlePaint = Paint().apply {
            color = Color.parseColor("#0E9F57")
            textSize = 20f
            isFakeBoldText = true
        }
        val headingPaint = Paint().apply {
            color = Color.parseColor("#111827")
            textSize = 14f
            isFakeBoldText = true
        }
        val subHeadingPaint = Paint().apply {
            color = Color.parseColor("#0E9F57")
            textSize = 11.5f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1F2937")
            textSize = 10f
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#6B7280")
            textSize = 9f
        }

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > pageHeight - margin) {
                document.finishPage(page)
                pageNum++
                page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
        }

        fun drawWrappedLine(text: String, paint: Paint, indent: Float = 0f, lineHeight: Float = 14f) {
            val maxWidth = pageWidth - margin * 2 - indent
            val words = text.split(" ")
            var line = StringBuilder()
            for (word in words) {
                val test = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(test) > maxWidth && line.isNotEmpty()) {
                    ensureSpace(lineHeight)
                    canvas.drawText(line.toString(), margin + indent, y, paint)
                    y += lineHeight
                    line = StringBuilder(word)
                } else {
                    line = StringBuilder(test)
                }
            }
            if (line.isNotEmpty()) {
                ensureSpace(lineHeight)
                canvas.drawText(line.toString(), margin + indent, y, paint)
                y += lineHeight
            }
        }

        canvas.drawText("NutriFit AI — 7-Day Personalized Diet Plan", margin, y, titlePaint)
        y += 24f
        drawWrappedLine("Prepared for: ${profile.displayName} | Goal: ${plan.goal} | Daily Target: ${plan.dailyCalorieTarget} kcal", headingPaint)
        drawWrappedLine("Macros Target: P ${profile.proteinTargetG}g • C ${profile.carbsTargetG}g • F ${profile.fatTargetG}g | Budget: ${plan.budgetTier} (~₹${plan.estimatedWeeklyCostInr}/week)", bodyPaint)
        if (profile.allergies.isNotEmpty()) {
            drawWrappedLine("Allergy Exclusions: ${profile.allergies.joinToString(", ")}", mutedPaint)
        }
        drawWrappedLine("Note: General wellness plan only. Consult a doctor or dietitian for medical conditions.", mutedPaint)
        y += 10f

        days.forEach { day ->
            ensureSpace(44f)
            canvas.drawText("${day.dayName} — ${day.totalCalories} kcal (P ${day.totalProteinG}g, C ${day.totalCarbsG}g, F ${day.totalFatG}g) • ~₹${day.estimatedCostInr}", margin, y, headingPaint)
            y += 18f

            day.meals.forEach { meal ->
                ensureSpace(34f)
                drawWrappedLine("${meal.slot}: ${meal.foodName} (${meal.calories} kcal | P ${meal.proteinG}g C ${meal.carbsG}g F ${meal.fatG}g)", subHeadingPaint, indent = 8f)
                val ingSummary = meal.ingredients.joinToString(", ") { "${it.foodName} (${it.quantityGrams.roundToInt()}g / ${it.householdMeasure})" }
                drawWrappedLine("Ingredients: $ingSummary", bodyPaint, indent = 14f)
                if (meal.prepSteps.isNotBlank()) {
                    drawWrappedLine("Prep: ${meal.prepSteps}", mutedPaint, indent = 14f)
                }
                y += 4f
            }
            y += 8f
        }

        ensureSpace(40f)
        canvas.drawText("Weekly Shopping List (Estimated Total: ₹${plan.estimatedWeeklyCostInr})", margin, y, titlePaint)
        y += 22f
        shopping.forEach { (category, list) ->
            ensureSpace(24f)
            canvas.drawText(category.labelEn, margin, y, headingPaint)
            y += 15f
            list.forEach { item ->
                val qtyStr = if (item.totalGrams >= 1000) "${(item.totalGrams / 100.0).roundToInt() / 10.0} kg" else "${item.totalGrams.roundToInt()} g"
                val statusTag = if (item.verified) "" else " [Est.]"
                drawWrappedLine("• ${item.foodName}: $qtyStr (~₹${item.estimatedCostInr})$statusTag", bodyPaint, indent = 10f)
            }
            y += 6f
        }

        document.finishPage(page)
        context.contentResolver.openOutputStream(outputUri)?.use { out ->
            document.writeTo(out)
        } ?: error("Unable to open output stream for PDF export.")
        document.close()
    }
}
