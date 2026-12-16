package com.fintrack.apiservice.common.ratelimit;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@Getter
@Setter
@ConfigurationProperties(prefix = "fintrack.rate-limit")
public class RateLimitProperties {

    private int loginLimit;
    private Duration loginWindow;
    private int registrationLimit;
    private Duration registrationWindow;
    private int refreshLimit = 30;
    private Duration refreshWindow = Duration.ofMinutes(1);
    private int passwordResetLimit = 5;
    private Duration passwordResetWindow = Duration.ofMinutes(15);
    private int authenticatedUserLimit;
    private Duration authenticatedUserWindow;
    private int importSubmissionLimit;
    private Duration importSubmissionWindow;
}
