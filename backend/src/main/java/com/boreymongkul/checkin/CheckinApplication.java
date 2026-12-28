package com.boreymongkul.checkin;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CheckinApplication {
  public static void main(String[] args) {
    SpringApplication.run(CheckinApplication.class, args);
  }

  /** The time always comes from the server, never from the phone. */
  @Bean
  @Profile("!compare")
  Clock clock(CompanyRules rules) {
    return Clock.system(rules.timezone());
  }
}
