package it.finanze.sanita.fse2.ms.gtw.dispatcher.utility;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.TimeZone;

import org.junit.jupiter.api.Test;

/**
 * Verifica che il submissionTime sia espresso in UTC indipendentemente dal timezone della JVM.
 */
class DateUtilitySubmissionTimeTest {

	@Test
	void currentIniDateIsUtcEvenWithRomeDefaultTimezone() {
		TimeZone original = TimeZone.getDefault();
		try {
			TimeZone.setDefault(TimeZone.getTimeZone("Europe/Rome"));

			String value = DateUtility.getCurrentIniDateUtc();

			LocalDateTime parsed = LocalDateTime.parse(value, DateTimeFormatter.ofPattern(DateUtility.INI_DATE_PATTERN));
			LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);
			long diffSeconds = Math.abs(Duration.between(parsed, nowUtc).getSeconds());
			assertTrue(diffSeconds < 5, "submissionTime non in UTC: " + value + " vs " + nowUtc);
		} finally {
			TimeZone.setDefault(original);
		}
	}
}
