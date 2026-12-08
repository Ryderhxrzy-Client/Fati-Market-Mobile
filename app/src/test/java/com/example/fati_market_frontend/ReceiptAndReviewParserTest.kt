package com.fati_market

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test

class ReceiptAndReviewParserTest {

    @Test
    fun `parseReceipt reads both buyer and original seller details`() {
        val json = JSONObject(
            """
            {
              "data": {
                "receipt_no": "FM-000042",
                "issued_at": "2026-12-08T10:00:00Z",
                "is_official": true,
                "status_label": "completed",
                "store_name": "Ofelia Store",
                "buyer": { "name": "Juan Dela Cruz", "email": "juan@student.fatima.edu.ph" },
                "seller": { "user_id": 7, "name": "Maria Santos", "email": "maria@student.fatima.edu.ph" },
                "item": { "title": "Anatomy Textbook", "photo": "https://cdn.test/book.jpg" },
                "subtotal": "250.00",
                "points_used": 0,
                "points_discount_amount": "0.00",
                "amount_paid": "250.00",
                "remaining_balance": "0.00",
                "remaining_balance_status": "paid",
                "reward_points_earned": 2,
                "payment_method_label": "Cash at store",
                "payment_status": "verified"
              }
            }
            """.trimIndent()
        )

        val receipt = parseReceipt(json)
        assertEquals("Juan Dela Cruz", receipt.buyerName)
        assertEquals("juan@student.fatima.edu.ph", receipt.buyerEmail)
        assertEquals("Maria Santos", receipt.sellerName)
        assertEquals("maria@student.fatima.edu.ph", receipt.sellerEmail)
        assertEquals("Anatomy Textbook", receipt.itemTitle)
    }

    @Test
    fun `parseReviewsSummary parses average, breakdown, and reviews`() {
        val json = JSONObject(
            """
            {
              "summary": {
                "average_rating": 4.8,
                "total_reviews": 2,
                "breakdown": { "5": 1, "4": 1, "3": 0, "2": 0, "1": 0 }
              },
              "data": [
                {
                  "review_id": 10,
                  "transaction_id": 42,
                  "item_id": 9,
                  "item_title": "Scientific Calculator",
                  "rating": 5,
                  "comment": "Works great!",
                  "reviewer_name": "Ana Reyes",
                  "created_at": "2026-12-08T10:00:00Z"
                }
              ]
            }
            """.trimIndent()
        )

        val summary = parseReviewsSummary(json)
        assertEquals(4.8, summary.averageRating, 0.001)
        assertEquals(2, summary.totalReviews)
        assertEquals(1, summary.breakdown[5])
        assertEquals(1, summary.reviews.size)
        assertEquals("Ana Reyes", summary.reviews[0].reviewerName)
        assertEquals("Works great!", summary.reviews[0].comment)
    }

    @Test
    fun `parseTransaction parses embedded buyer review`() {
        val json = JSONObject(
            """
            {
              "transaction_id": 42,
              "item_id": 9,
              "status": "completed",
              "payment_status": "verified",
              "can_review": false,
              "review": {
                "review_id": 10,
                "transaction_id": 42,
                "item_id": 9,
                "item_title": "Scientific Calculator",
                "rating": 5,
                "comment": "Smooth pickup!",
                "reviewer_name": "Ana Reyes"
              }
            }
            """.trimIndent()
        )

        val tx = parseTransaction(json)
        assertFalse(tx.canReview)
        assertNotNull(tx.review)
        assertEquals(5, tx.review?.rating)
        assertEquals("Smooth pickup!", tx.review?.comment)
    }
}
