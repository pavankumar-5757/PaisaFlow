package com.example

import com.example.data.model.TransactionType
import com.example.util.GeminiCategorySuggester
import com.example.util.UpiPaymentDetails
import com.example.util.UpiQrParser
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun testCategoryClassification_foodAndDining() {
    val result = GeminiCategorySuggester.localClassify("Swiggy Biryani Order", TransactionType.DEBIT)
    assertEquals("Food & Dining", result.category)
  }

  @Test
  fun testCategoryClassification_reasonRelatedToFood() {
    val testCases = listOf(
      "food",
      "some food",
      "payment for food",
      "dinner with team",
      "lunch at office cafeteria",
      "pizza party",
      "Starbucks latte",
      "tea and snacks",
      "canteen mess food",
      "McDonalds burger meal",
      "ice cream parlor"
    )
    for (reason in testCases) {
      val res = GeminiCategorySuggester.localClassify(reason, TransactionType.DEBIT)
      assertEquals("Reason '$reason' must be categorized as 'Food & Dining'", "Food & Dining", res.category)
    }
  }

  @Test
  fun testCategoryClassification_transport() {
    val result = GeminiCategorySuggester.localClassify("Uber ride to airport", TransactionType.DEBIT)
    assertEquals("Transport & Fuel", result.category)
  }

  @Test
  fun testCategoryClassification_shopping() {
    val result = GeminiCategorySuggester.localClassify("Amazon purchase sneakers", TransactionType.DEBIT)
    assertEquals("Shopping", result.category)
  }

  @Test
  fun testCategoryClassification_bills() {
    val result = GeminiCategorySuggester.localClassify("Electricity bill payment", TransactionType.DEBIT)
    assertEquals("Bills & Utilities", result.category)
  }

  @Test
  fun testCategoryClassification_income() {
    val result = GeminiCategorySuggester.localClassify("Monthly salary credited by Acme Corp", TransactionType.CREDIT)
    assertEquals("Salary", result.category)
  }

  @Test
  fun testUpiQrParser_standardUri() {
    val qr = "upi://pay?pa=merchant@okhdfcbank&pn=SuperStore&am=250.00&cu=INR&tn=Groceries"
    val parsed = UpiQrParser.parse(qr)
    assertNotNull(parsed)
    assertEquals("merchant@okhdfcbank", parsed?.upiId)
    assertEquals("SuperStore", parsed?.payeeName)
    assertEquals(250.0, parsed?.initialAmount)
    assertEquals("Groceries", parsed?.transactionNote)
  }

  @Test
  fun testUpiQrParser_plainVpa() {
    val qr = "pavan@okaxis"
    val parsed = UpiQrParser.parse(qr)
    assertNotNull(parsed)
    assertEquals("pavan@okaxis", parsed?.upiId)
    assertEquals("Pavan", parsed?.payeeName)
    assertEquals("Axis Bank", parsed?.bankName)
  }

  @Test
  fun testUpiQrParser_bharatQr() {
    val bqr = "00020101021126320010A0000005240114merchant@paytm5204549953033565406150.005802IN5911Pavan Store6009Hyderabad6304ABCD"
    val parsed = UpiQrParser.parse(bqr)
    assertNotNull(parsed)
    assertEquals("merchant@paytm", parsed?.upiId)
    assertEquals("Pavan Store", parsed?.payeeName)
    assertEquals(150.0, parsed?.initialAmount)
  }

  @Test
  fun testUpiQrParser_buildUpiUriString_formatsAmountStrictly() {
    val details = UpiPaymentDetails(
      upiId = "bunnypavan@okhdfcbank",
      payeeName = "Bunny Pavan",
      rawQrString = "upi://pay?pa=bunnypavan@okhdfcbank&pn=Bunny+Pavan"
    )
    val uriString = UpiQrParser.buildUpiUriString(details, 500.5, "Lunch with team")
    assertTrue(uriString.startsWith("upi://pay?"))
    assertTrue(uriString.contains("pa=bunnypavan@okhdfcbank"))
    assertTrue(uriString.contains("am=500.50"))
    assertTrue(uriString.contains("cu=INR"))
  }

  @Test
  fun testUpiQrParser_staticMerchantQr_preservesOrgidModeAndSignature() {
    val rawMerchantQr = "upi://pay?pa=shopkeeper@ybl&pn=Gupta%20Store&mc=5411&mode=01&orgid=159003&tid=T101&mid=M101&sign=MEQCIB2Signature123"
    val parsed = UpiQrParser.parse(rawMerchantQr)
    assertNotNull(parsed)

    val uriString = UpiQrParser.buildUpiUriString(parsed!!, 150.0, "")
    assertTrue(uriString.startsWith("upi://pay?"))
    assertTrue(uriString.contains("pa=shopkeeper@ybl"))
    assertTrue(uriString.contains("am=150.00"))
    assertTrue(uriString.contains("mode=01"))
    assertTrue(uriString.contains("orgid=159003"))
    assertTrue(uriString.contains("tid=T101"))
    assertTrue(uriString.contains("mid=M101"))
    assertTrue(uriString.contains("sign=MEQCIB2Signature123"))
    assertTrue(uriString.contains("mc=5411"))
    assertFalse(uriString.contains("&tr="))
  }

  @Test
  fun testUpiQrParser_p2pTransfer_neverInjectsSyntheticTr() {
    val rawP2pQr = "upi://pay?pa=friend@okaxis&pn=Friend%20Name"
    val parsed = UpiQrParser.parse(rawP2pQr)
    assertNotNull(parsed)

    val uriString = UpiQrParser.buildUpiUriString(parsed!!, 500.0, "")
    assertTrue(uriString.startsWith("upi://pay?"))
    assertTrue(uriString.contains("pa=friend@okaxis"))
    assertTrue(uriString.contains("am=500.00"))
    assertFalse(uriString.contains("tr="))
    assertFalse(uriString.contains("mc="))
  }

  @Test
  fun testUpiQrParser_dynamicMerchantQr_untouchedWhenAmountMatches() {
    val rawDynamicQr = "upi://pay?pa=starbucks.pay@oksbi&pn=Starbucks%20Coffee%20India&am=350.00&cu=INR&tn=Caramel%20Frappuccino"
    val parsed = UpiQrParser.parse(rawDynamicQr)
    assertNotNull(parsed)

    val uriString = UpiQrParser.buildUpiUriString(parsed!!, 350.0, "")
    assertEquals(rawDynamicQr, uriString)
  }
}

