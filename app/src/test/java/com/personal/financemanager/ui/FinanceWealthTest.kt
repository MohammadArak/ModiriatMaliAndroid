package com.personal.financemanager.ui
import com.personal.financemanager.data.WealthItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
class FinanceWealthTest {
@Test fun calculatesNetWorthFromBankAssetsReceivablesAndLiabilities(){val items=listOf(item("a1","ASSET","کارگزاری مفید","سرمایه‌گذاری",20_000_000L),item("r1","RECEIVABLE","طلب از علی","طلب شخصی",5_000_000L),item("l1","LIABILITY","وام","وام",7_000_000L));val s=WealthAnalytics.build(10_000_000L,items);assertEquals(20_000_000L,s.manualAssetsToman);assertEquals(5_000_000L,s.receivablesToman);assertEquals(7_000_000L,s.liabilitiesToman);assertEquals(35_000_000L,s.grossAssetsToman);assertEquals(28_000_000L,s.netWorthToman);assertTrue(s.debtToAssetsRatio in 0.19..0.21)}
@Test fun ignoresDeletedOrExcludedItems(){val s=WealthAnalytics.build(3_000_000L,listOf(item("a1","ASSET","طلا","طلا و ارز",4_000_000L),item("a2","ASSET","نمایشی","سایر",100_000_000L,false),item("l1","LIABILITY","قدیمی","قرض",20_000_000L,deletedAt=123L)));assertEquals(7_000_000L,s.grossAssetsToman);assertEquals(0L,s.liabilitiesToman);assertEquals(7_000_000L,s.netWorthToman)}
@Test fun liabilitiesCanMakeNetWorthNegative(){assertEquals(-10_000_000L,WealthAnalytics.build(5_000_000L,listOf(item("l1","LIABILITY","بدهی","قرض",15_000_000L))).netWorthToman)}
private fun item(id:String,kind:String,title:String,category:String,amount:Long,include:Boolean=true,deletedAt:Long?=null)=WealthItemEntity(id,kind,title,category,amount,null,include,1L,1L,deletedAt)
}
