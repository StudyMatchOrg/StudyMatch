package pt.upt.studymatch.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The academic time zone (Europe/Lisbon unless {@code studymatch.time-zone} says otherwise).
 * Assessment dates and times are stored as local values of this zone, without converting to UTC,
 * so a date never moves to the day before or after; "now" (e.g. to tell upcoming assessments from
 * past ones) is also taken in this zone.
 */
@Configuration
public class TimeConfig {

    @Bean
    Clock clock(@Value("${studymatch.time-zone:Europe/Lisbon}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
