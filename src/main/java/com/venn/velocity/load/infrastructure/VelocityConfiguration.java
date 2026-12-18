package com.venn.velocity.load.infrastructure;

import com.venn.velocity.load.domain.Money;
import com.venn.velocity.load.domain.VelocityLimits;
import com.venn.velocity.load.domain.VelocityPolicy;
import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(VelocityConfiguration.LimitProperties.class)
public class VelocityConfiguration {

    @Bean
    VelocityPolicy velocityPolicy(LimitProperties properties) {
        return new VelocityPolicy(new VelocityLimits(
                new Money(properties.dailyAmount()),
                new Money(properties.weeklyAmount()),
                properties.dailyCount()));
    }

    @ConfigurationProperties("velocity.limits")
    record LimitProperties(BigDecimal dailyAmount, BigDecimal weeklyAmount, int dailyCount) {
    }
}
