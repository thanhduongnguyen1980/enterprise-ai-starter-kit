package com.enterprise.tfx.referencedata.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BusinessDayCalculatorTest {

    private final BusinessDayCalculator calculator = new BusinessDayCalculator();

    @Test
    void calculatesStandardTPlus2AcrossWeekdaysAndWeekends() {
        // 2026-12-14 is Monday -> T+2 = Wednesday 2026-12-16
        assertThat(calculator.calculateSpotDate(LocalDate.of(2026, 12, 14), 2, Set.of(), Set.of()))
                .isEqualTo(LocalDate.of(2026, 12, 16));

        // 2026-12-17 is Thursday -> +1 Fri Dec 18, skip Sat/Sun, +2 Mon Dec 21
        assertThat(calculator.calculateSpotDate(LocalDate.of(2026, 12, 17), 2, Set.of(), Set.of()))
                .isEqualTo(LocalDate.of(2026, 12, 21));

        // 2026-12-18 is Friday -> skip Sat/Sun, +1 Mon Dec 21, +2 Tue Dec 22
        assertThat(calculator.calculateSpotDate(LocalDate.of(2026, 12, 18), 2, Set.of(), Set.of()))
                .isEqualTo(LocalDate.of(2026, 12, 22));

        // Trade on Saturday Dec 19 -> +1 Mon Dec 21, +2 Tue Dec 22
        assertThat(calculator.calculateSpotDate(LocalDate.of(2026, 12, 19), 2, Set.of(), Set.of()))
                .isEqualTo(LocalDate.of(2026, 12, 22));
    }

    @Test
    void supportsUsdCadTPlus1SpotConventionAndSkipsJointHolidays() {
        // Normal Monday -> Tuesday (T+1)
        assertThat(calculator.calculateSpotDate(LocalDate.of(2026, 6, 29), 1, Set.of(), Set.of()))
                .isEqualTo(LocalDate.of(2026, 6, 30));

        // Tuesday 2026-06-30 with Canada Day (2026-07-01) -> skips Jul 1 to Thu Jul 2
        Set<LocalDate> cadHolidays = Set.of(LocalDate.of(2026, 7, 1));
        assertThat(calculator.calculateSpotDate(LocalDate.of(2026, 6, 30), 1, Set.of(), cadHolidays))
                .isEqualTo(LocalDate.of(2026, 7, 2));

        // Thursday 2026-07-02 with US Independence Day Observed (Fri 2026-07-03) -> skips Fri + Sat/Sun -> Mon 2026-07-06
        Set<LocalDate> usdHolidays = Set.of(LocalDate.of(2026, 7, 3));
        assertThat(calculator.calculateSpotDate(LocalDate.of(2026, 7, 2), 1, usdHolidays, cadHolidays))
                .isEqualTo(LocalDate.of(2026, 7, 6));
    }

    @Test
    void skipsOverlappingMultiDayHolidaysAcrossBothCurrencies() {
        // Wed 2026-04-29 (USD/VND T+2):
        // Thu Apr 30 = VN holiday, Fri May 1 = VN holiday, Sat/Sun May 2-3 = weekend, Mon May 4 = US holiday (synthetic overlap)
        Set<LocalDate> usdHolidays = Set.of(LocalDate.of(2026, 5, 4));
        Set<LocalDate> vndHolidays = Set.of(
                LocalDate.of(2026, 4, 30),
                LocalDate.of(2026, 5, 1)
        );

        // +1 business day = Tue May 5, +2 business day = Wed May 6
        assertThat(calculator.calculateSpotDate(LocalDate.of(2026, 4, 29), 2, usdHolidays, vndHolidays))
                .isEqualTo(LocalDate.of(2026, 5, 6));
    }

    @Test
    void handlesYearEndAndLeapYearTransitionsAccurately() {
        // Wed 2026-12-30 with Thu Dec 31 (JPY bank holiday) and Fri Jan 1, 2027 (joint New Year)
        Set<LocalDate> jpyHolidays = Set.of(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1));
        Set<LocalDate> vndHolidays = Set.of(LocalDate.of(2027, 1, 1));
        // Skip Dec 31, Jan 1, Sat Jan 2, Sun Jan 3 -> +1 Mon Jan 4, +2 Tue Jan 5, 2027
        assertThat(calculator.calculateSpotDate(LocalDate.of(2026, 12, 30), 2, jpyHolidays, vndHolidays))
                .isEqualTo(LocalDate.of(2027, 1, 5));

        // Leap year 2028: Fri 2028-02-25 + 2 business days -> skip Sat/Sun -> Mon Feb 28 (+1), Tue Feb 29 (+2)
        assertThat(calculator.calculateSpotDate(LocalDate.of(2028, 2, 25), 2, Set.of(), Set.of()))
                .isEqualTo(LocalDate.of(2028, 2, 29));

        // Non-leap year 2026: Thu 2026-02-26 + 2 business days -> Fri Feb 27 (+1), skip Sat/Sun, Mon Mar 2 (+2)
        assertThat(calculator.calculateSpotDate(LocalDate.of(2026, 2, 26), 2, Set.of(), Set.of()))
                .isEqualTo(LocalDate.of(2026, 3, 2));
    }

    @Test
    void appliesFollowingModifiedFollowingPrecedingAndModifiedPrecedingRollConventions() {
        // Sat 2026-05-30 (month end)
        LocalDate satMay30 = LocalDate.of(2026, 5, 30);
        assertThat(calculator.adjust(satMay30, RollConvention.FOLLOWING, Set.of()))
                .isEqualTo(LocalDate.of(2026, 6, 1));
        assertThat(calculator.adjust(satMay30, RollConvention.MODIFIED_FOLLOWING, Set.of()))
                .isEqualTo(LocalDate.of(2026, 5, 29));
        // If Fri May 29 is also a holiday, MODIFIED_FOLLOWING rolls back to Thu May 28
        assertThat(calculator.adjust(satMay30, RollConvention.MODIFIED_FOLLOWING, Set.of(LocalDate.of(2026, 5, 29))))
                .isEqualTo(LocalDate.of(2026, 5, 28));

        // Sun 2026-03-01 (month start)
        LocalDate sunMar1 = LocalDate.of(2026, 3, 1);
        assertThat(calculator.adjust(sunMar1, RollConvention.PRECEDING, Set.of()))
                .isEqualTo(LocalDate.of(2026, 2, 27));
        assertThat(calculator.adjust(sunMar1, RollConvention.MODIFIED_PRECEDING, Set.of()))
                .isEqualTo(LocalDate.of(2026, 3, 2));

        // Already a business day -> unchanged under every convention
        LocalDate wedMay27 = LocalDate.of(2026, 5, 27);
        for (RollConvention convention : RollConvention.values()) {
            assertThat(calculator.adjust(wedMay27, convention, Set.of())).isEqualTo(wedMay27);
        }
    }

    @Test
    void supportsValueTodayTPlus0AndNegativeBusinessDayOffsets() {
        // T+0 on a weekday stays same day; T+0 on Saturday rolls FOLLOWING to Monday
        assertThat(calculator.calculateSpotDate(LocalDate.of(2026, 12, 17), 0, Set.of(), Set.of()))
                .isEqualTo(LocalDate.of(2026, 12, 17));
        assertThat(calculator.calculateSpotDate(LocalDate.of(2026, 12, 19), 0, Set.of(), Set.of()))
                .isEqualTo(LocalDate.of(2026, 12, 21));

        // Negative offset: Mon 2026-12-21 minus 2 business days -> Fri Dec 18 (-1), Thu Dec 17 (-2)
        assertThat(calculator.addBusinessDays(LocalDate.of(2026, 12, 21), -2, Set.of()))
                .isEqualTo(LocalDate.of(2026, 12, 17));

        assertThatThrownBy(() -> calculator.calculateSpotDate(LocalDate.of(2026, 12, 17), -1, Set.of(), Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void validatesValueDateAgainstTradeDateWeekendsAndBothCurrencyHolidays() {
        LocalDate tradeDate = LocalDate.of(2026, 12, 17);
        Set<LocalDate> usdHolidays = Set.of(LocalDate.of(2026, 12, 25));
        Set<LocalDate> vndHolidays = Set.of(LocalDate.of(2026, 12, 24));

        // Before trade date -> invalid
        assertThat(calculator.isValidValueDate(tradeDate, LocalDate.of(2026, 12, 16), usdHolidays, vndHolidays)).isFalse();
        // Saturday -> invalid
        assertThat(calculator.isValidValueDate(tradeDate, LocalDate.of(2026, 12, 19), usdHolidays, vndHolidays)).isFalse();
        // Base currency holiday -> invalid
        assertThat(calculator.isValidValueDate(tradeDate, LocalDate.of(2026, 12, 25), usdHolidays, vndHolidays)).isFalse();
        // Quote currency holiday -> invalid
        assertThat(calculator.isValidValueDate(tradeDate, LocalDate.of(2026, 12, 24), usdHolidays, vndHolidays)).isFalse();
        // Valid business day >= tradeDate
        assertThat(calculator.isValidValueDate(tradeDate, LocalDate.of(2026, 12, 21), usdHolidays, vndHolidays)).isTrue();
    }
}
