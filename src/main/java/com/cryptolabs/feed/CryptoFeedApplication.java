package com.cryptolabs.feed;

import com.cryptolabs.feed.config.CryptoFeedProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(CryptoFeedProperties.class)
public class CryptoFeedApplication {

    public static void main(String[] args) {
        SpringApplication.run(CryptoFeedApplication.class, args);
    }
}
