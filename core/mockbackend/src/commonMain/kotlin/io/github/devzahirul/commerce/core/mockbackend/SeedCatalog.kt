package io.github.devzahirul.commerce.core.mockbackend

import io.github.devzahirul.commerce.core.network.dto.CategoryDto
import io.github.devzahirul.commerce.core.network.dto.ProductDto
import kotlin.random.Random

/** Deterministic seed data: the same products, prices and stock on every run and every platform. */
internal object SeedCatalog {
    val categories =
        listOf(
            CategoryDto("electronics", "Electronics"),
            CategoryDto("home", "Home & Kitchen"),
            CategoryDto("fashion", "Fashion"),
            CategoryDto("books", "Books"),
            CategoryDto("sports", "Sports & Outdoors"),
        )

    private val names =
        mapOf(
            "electronics" to
                listOf(
                    "Wireless Earbuds",
                    "Noise-Cancelling Headphones",
                    "Smart Watch",
                    "Bluetooth Speaker",
                    "4K Action Camera",
                    "Mechanical Keyboard",
                    "USB-C Hub",
                    "Portable SSD 1TB",
                    "E-Reader",
                    "Fitness Tracker",
                ),
            "home" to
                listOf(
                    "Pour-Over Coffee Set",
                    "Cast Iron Skillet",
                    "Ceramic Mug Set",
                    "Chef's Knife",
                    "Linen Throw Blanket",
                    "Aroma Diffuser",
                    "Bamboo Cutting Board",
                    "Glass Food Containers",
                    "Desk Lamp",
                    "Indoor Plant Pot",
                ),
            "fashion" to
                listOf(
                    "Merino Wool Sweater",
                    "Canvas Sneakers",
                    "Leather Belt",
                    "Denim Jacket",
                    "Cotton T-Shirt",
                    "Rain Jacket",
                    "Wool Beanie",
                    "Silk Scarf",
                    "Chino Trousers",
                    "Minimalist Wallet",
                ),
            "books" to
                listOf(
                    "Kotlin in Depth",
                    "Designing Data-Intensive Apps",
                    "Clean Architecture",
                    "The Pragmatic Programmer",
                    "Refactoring",
                    "Domain-Driven Design",
                    "Working Effectively with Legacy Code",
                    "Accelerate",
                ),
            "sports" to
                listOf(
                    "Yoga Mat",
                    "Adjustable Dumbbells",
                    "Trail Running Shoes",
                    "Insulated Water Bottle",
                    "Camping Hammock",
                    "Resistance Bands",
                    "Cycling Helmet",
                    "Hiking Backpack 30L",
                ),
        )

    fun products(): List<ProductDto> {
        val random = Random(seed = 42)
        var index = 0
        return categories.flatMap { category ->
            names.getValue(category.id).map { name ->
                index++
                val id = "p%03d".format(index)
                ProductDto(
                    id = id,
                    title = name,
                    description =
                        "$name — thoughtfully designed, built to last and backed by a 2-year warranty. " +
                            "Free returns within 30 days.",
                    priceMinor = (random.nextInt(9, 300) * 100L) - 1,
                    currency = "USD",
                    imageUrl = "https://picsum.photos/seed/kmp-$id/600/600",
                    category = category,
                    rating = (30 + random.nextInt(0, 21)) / 10.0,
                    ratingCount = random.nextInt(3, 2_500),
                    // A few products are deliberately out of / low on stock to exercise those UI states.
                    stock =
                        when (index % 11) {
                            0 -> 0
                            1 -> 3
                            else -> random.nextInt(6, 60)
                        },
                )
            }
        }
    }
}

// String.format is JVM-only; tiny multiplatform replacement for "%03d".
private fun String.format(value: Int): String = replace("%03d", value.toString().padStart(3, '0'))
