package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceAccountsTest {
    @Test fun detectsInternalTransferBetweenTrackedAccountsAndSeparatesFee(){val base=1_700_000_000_000L;val outgoing=tx("out","EXPENSE",3_801_275L,"ملت","8546758431",59_014_097L,base,contextKind="TRANSFER",contextAmount=3_792_275L,feeAmount=9_000L);val incoming=tx("in","INCOME",3_792_275L,"مهر ایران","300396546654",100_000_000L,base+3*60_000L);val a=AccountAnalytics.build(listOf(outgoing,incoming),base+10*60_000L);assertEquals(2,a.accounts.size);assertEquals(1,a.internalTransfers.size);val t=a.internalTransfers.single();assertEquals(379_227L,t.amountToman);assertEquals(900L,t.feeToman);assertTrue("out" in a.internalTransferTransactionIds);assertTrue("in" in a.internalTransferTransactionIds)}
    @Test fun financeTotalsExcludePrincipalButIncludeFeeAndPendingExpense() {
        val base = 1_700_000_000_000L
        val outgoing = tx("out", "EXPENSE", 10_000_450L, "ملت", "8546758431", 62_815_372L, base,
            contextKind = "TRANSFER", contextAmount = 10_000_000L, feeAmount = 450L)
        val incoming = tx("in", "INCOME", 10_000_000L, "مهر ایران", "300396546654", 90_000_000L, base + 2 * 60_000L)
        val pending = tx("food", "EXPENSE", 2_500_000L, "ملت", "8546758431", 60_315_372L, base + 5 * 60_000L, status = "PENDING")
        val snapshot = FinanceAnalytics.build(listOf(outgoing, incoming, pending), nowMillis = base + 10 * 60_000L)
        assertEquals(250_045L, snapshot.expenseToman)
        assertEquals(0L, snapshot.incomeToman)
        assertEquals(1, snapshot.internalTransfers.size)
    }
    private fun tx(id:String,type:String,amount:Long,bank:String,account:String,balance:Long,at:Long,status:String="CONFIRMED",contextKind:String?=null,contextAmount:Long?=null,feeAmount:Long?=null)=TransactionEntity(id,"d-$id",type,amount,"RIAL",balance,"RIAL",bank,account,"BANK","sample-$id",at,at,if(status!="CONFIRMED") null else if(contextKind=="TRANSFER") "انتقال" else "سایر",null,null,status,"SMS",1.0,"SYNCED",null,if(contextKind=="TRANSFER")"610433*9686" else null,contextKind,contextAmount,contextAmount?.let{"RIAL"},feeAmount,null,null,null,at,at,null)
}
