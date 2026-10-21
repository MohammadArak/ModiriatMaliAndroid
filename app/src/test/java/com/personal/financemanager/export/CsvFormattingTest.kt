package com.personal.financemanager.export

import org.junit.Assert.assertEquals
import org.junit.Test

class CsvFormattingTest {
    @Test fun quotesPersianTextCommasNewlinesAndQuotes() {
        assertEquals("\"خرید, \"\"روزانه\"\"\nملت\"", csvCell("خرید, \"روزانه\"\nملت"))
        assertEquals("\"123456\"", csvCell("123456"))
        assertEquals("\"\"", csvCell(""))
    }

    @Test fun spreadsheetFormulasRemainTextIncludingLeadingWhitespace() {
        for (value in listOf("=1+1", "+SUM(A1)", "-2+3", "@SUM(A1)", "  =1+1", "\t=1+1", "\r=1+1", "\n=1+1")) {
            assertEquals("\"'$value\"", csvCell(value))
        }
    }
}
