package com.wodtracker.users.support;

import com.wodtracker.users.config.CorsProperties;
import com.wodtracker.users.config.JwtProperties;
import com.wodtracker.users.security.JwtConfig;
import com.wodtracker.users.security.SecurityConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

/** Real security configuration for {@code @WebMvcTest} slices, which do not load configuration classes. */
@TestConfiguration(proxyBeanMethods = false)
@Import({SecurityConfig.class, JwtConfig.class})
@EnableConfigurationProperties({JwtProperties.class, CorsProperties.class})
public class WebSecurityTestConfig {
}
