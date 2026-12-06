package com.bluenet.web.infrastructure.migration;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** 一次性迁移 Job 出口：Flyway 初始化成功后立即结束，失败则在初始化阶段直接失败。 */
@Component
@Profile("migration")
public class FlywayMigrationRunner implements CommandLineRunner {
    private final ConfigurableApplicationContext applicationContext;

    public FlywayMigrationRunner(ConfigurableApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
    }

    @Override
    public void run(String... args) {
        System.exit(SpringApplication.exit(applicationContext, () -> 0));
    }
}
