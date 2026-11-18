package com.companywe.communitydr.api.config;

import com.querydsl.jpa.impl.JPAQueryFactory;
import com.querydsl.sql.PostgreSQLTemplates;
import com.querydsl.sql.SQLQueryFactory;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

@Configuration
@RequiredArgsConstructor
public class QuerydslConfig {
    @PersistenceContext
    private EntityManager entityManager;
    private final DataSource dataSource;

    @Bean
    public JPAQueryFactory jpaQueryFactory() {
        return new JPAQueryFactory(entityManager);
    }

    @Bean
    public SQLQueryFactory sqlQueryFactory() {
        PostgreSQLTemplates postgreSQLTemplates = new PostgreSQLTemplates();
        com.querydsl.sql.Configuration configuration =
                new com.querydsl.sql.Configuration(postgreSQLTemplates);
        return new SQLQueryFactory(configuration, dataSource);
    }
}
