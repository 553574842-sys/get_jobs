package com.getjobs.worker.service;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class JobSearchCriteriaTest {
    @Test void enforcesTheExplicitTitleCityAndMonthlySalaryBeforeSending(){
        var c=new JobSearchCriteria(List.of("AI产品经理"),"北京",15000,30000,List.of("boss","51job"));
        assertNull(c.exclusion("AI 产品经理（Agent）","北京市·海淀区","20-40K·14薪"));
        assertNotNull(c.exclusion("AI产品经理","上海","20-30K"));assertNotNull(c.exclusion("销售经理","北京","20-30K"));
        assertNotNull(c.exclusion("AI产品经理","北京","5-8千/月"));assertNotNull(c.exclusion("AI产品经理","北京","面议"));
        assertNotNull(c.exclusion("AI产品经理实习生","北京","200-300元/天"));
    }
    @Test void keepsBaseMonthlyPaySeparateFromBonusMonthsAndConvertsAnnualPayExplicitly(){
        assertEquals(15000,JobSearchCriteria.monthlyPay("1.5-2万/月").minimum());
        assertEquals(20000,JobSearchCriteria.monthlyPay("1.5-2万/月").maximum());
        assertEquals(20000,JobSearchCriteria.monthlyPay("20-30K·16薪").minimum());
        assertEquals(25000,JobSearchCriteria.monthlyPay("30-60万/年").minimum());
        assertEquals(4500,JobSearchCriteria.monthlyPay("3-4.5千").maximum());
        assertEquals(0,JobSearchCriteria.monthlyPay("3K以下").minimum());
        assertEquals(Double.POSITIVE_INFINITY,JobSearchCriteria.monthlyPay("50K以上").maximum());
        assertNull(JobSearchCriteria.monthlyPay("薪资待遇优厚"));
    }
    @Test void anExplicitUnlimitedSalaryDoesNotPretendUnknownPayIsAKnownAmount(){
        var c=new JobSearchCriteria(List.of("产品经理"),"全国",null,null,List.of("liepin"));
        assertNull(c.exclusion("产品经理","未知地区","面议"));
        assertThrows(IllegalArgumentException.class,()->new JobSearchCriteria(List.of("产品经理"),"北京",30000,15000,List.of("boss")));
    }
}
