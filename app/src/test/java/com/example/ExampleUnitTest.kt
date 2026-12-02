package com.example

import com.example.model.AdjustmentType
import com.example.model.FinancialCalculator
import com.example.model.InvoiceLineInput
import com.example.model.TerbilangHelper
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class ExampleUnitTest {
    @Test
    fun invoiceCalculation_handlesDiscountsTaxDpAndRemainingCorrectly() {
        val items = listOf(
            InvoiceLineInput(
                name = "Router Mikrotik",
                quantity = BigDecimal("2"),
                unitPrice = BigDecimal("1500000"),
                discount = BigDecimal("100000")
            ),
            InvoiceLineInput(
                name = "Jasa Instalasi",
                quantity = BigDecimal("1"),
                unitPrice = BigDecimal("500000"),
                discount = BigDecimal.ZERO
            )
        )
        val totals = FinancialCalculator.compute(
            items = items,
            discountType = AdjustmentType.PERCENT,
            discountValue = BigDecimal("10"),
            taxType = AdjustmentType.PERCENT,
            taxValue = BigDecimal("11"),
            additionalFee = BigDecimal("50000"),
            downPayment = BigDecimal("1000000"),
            paidAmount = BigDecimal("500000")
        )
        // Gross = 3,500,000; itemDisc = 100,000; afterItem = 3,400,000
        // Invoice disc 10% = 340,000; totalDisc = 440,000; taxable = 3,060,000
        // Tax 11% = 336,600; addFee = 50,000; grand = 3,446,600
        // Remaining = 3,446,600 - 1,000,000 - 500,000 = 1,946,600
        assertEquals(BigDecimal("3500000.00"), totals.itemsGrossSubtotal)
        assertEquals(BigDecimal("440000.00"), totals.totalDiscount)
        assertEquals(BigDecimal("336600.00"), totals.taxAmount)
        assertEquals(BigDecimal("3446600.00"), totals.grandTotal)
        assertEquals(BigDecimal("1946600.00"), totals.remainingBalance)
    }

    @Test
    fun terbilang_formatsIndonesianRupiahCorrectly() {
        val result = TerbilangHelper.toTerbilang(BigDecimal("1550000"), "IDR")
        assertEquals("Satu Juta Lima Ratus Lima Puluh Ribu Rupiah", result)
    }
}
