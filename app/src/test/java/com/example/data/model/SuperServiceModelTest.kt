package com.example.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SuperServiceModelTest {

    @Test
    fun debtAndInvoiceBalances_computeAccurately() {
        val debt = DebtCase(principalAmount = 50000.0, recoveredAmount = 17500.0)
        assertEquals(32500.0, debt.balanceAmount, 0.01)

        val overRecovered = DebtCase(principalAmount = 10000.0, recoveredAmount = 12000.0)
        assertEquals(0.0, overRecovered.balanceAmount, 0.01)

        val invoice = Invoice(totalAmount = 11800.0, paidAmount = 5000.0)
        assertEquals(6800.0, invoice.balanceDue, 0.01)
    }

    @Test
    fun orgMember_roleAdminProperty_reflectsRole() {
        val admin = OrgMember(role = "admin")
        val staff = OrgMember(role = "staff")
        assertTrue(admin.isAdmin)
        assertTrue(!staff.isAdmin)
    }
}
