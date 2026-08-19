package com.personal.financemanager.ui
import com.personal.financemanager.data.FinancialGoalEntity
import com.personal.financemanager.data.GoalMovementEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
class GoalAnalyticsTest {
private val now=LocalDate.of(2026,8,19).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
@Test fun progressAndMonthlyPlanAreCalculated(){val target=LocalDate.of(2027,2,19).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();val g=FinancialGoalEntity("g1","ماشین","خرید خودرو",180_000_000,target,"HIGH","ACTIVE",now,now,null);val m=listOf(GoalMovementEntity("m1","g1",40_000_000,null,now,now,now,null),GoalMovementEntity("m2","g1",5_000_000,null,now,now,now,null));val r=GoalAnalytics.build(listOf(g),m,80_000_000,now).goals.single();assertEquals(45_000_000,r.savedToman);assertEquals(135_000_000,r.remainingToman);assertTrue(r.requiredMonthlyToman>0);assertTrue(r.progress in 0.24..0.26)}
@Test fun withdrawalsReduceSavedBalance(){val g=FinancialGoalEntity("g1","اضطراری","صندوق اضطراری",50_000_000,null,"MEDIUM","ACTIVE",now,now,null);val m=listOf(GoalMovementEntity("m1","g1",20_000_000,null,now,now,now,null),GoalMovementEntity("m2","g1",-3_000_000,null,now,now,now,null));assertEquals(17_000_000,GoalAnalytics.build(listOf(g),m,0,now).goals.single().savedToman)}
@Test fun completedGoalHasZeroRemaining(){val g=FinancialGoalEntity("g1","سفر","سفر",10_000_000,null,"LOW","ACTIVE",now,now,null);val m=listOf(GoalMovementEntity("m1","g1",12_000_000,null,now,now,now,null));val r=GoalAnalytics.build(listOf(g),m,0,now).goals.single();assertTrue(r.isCompleted);assertEquals(0,r.remainingToman)}
}
