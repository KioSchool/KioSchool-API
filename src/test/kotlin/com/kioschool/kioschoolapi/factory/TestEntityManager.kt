package com.kioschool.kioschoolapi.factory

import org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy
import org.springframework.boot.orm.jpa.hibernate.SpringImplicitNamingStrategy
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter

/**
 * 쿼리와 매핑을 메모리 DB(H2)에 실제로 실행해 보는 저장소 테스트에서 쓴다. 이름이 다르면 DB도 다르다.
 * 테이블은 엔티티로 만들므로 Liquibase changelog나 PostgreSQL 전용 동작은 검증하지 않는다.
 */
fun newH2EntityManagerFactory(name: String) = LocalContainerEntityManagerFactoryBean().apply {
    dataSource = DriverManagerDataSource("jdbc:h2:mem:$name;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
    setPackagesToScan("com.kioschool.kioschoolapi")
    jpaVendorAdapter = HibernateJpaVendorAdapter()
    setJpaPropertyMap(
        mapOf(
            "hibernate.hbm2ddl.auto" to "create-only",
            "hibernate.hbm2ddl.halt_on_error" to true,
            "hibernate.physical_naming_strategy" to CamelCaseToUnderscoresNamingStrategy::class.java.name,
            "hibernate.implicit_naming_strategy" to SpringImplicitNamingStrategy::class.java.name,
            // order, user는 H2 예약어라 따옴표가 필요하다.
            "hibernate.auto_quote_keyword" to true,
        )
    )
    afterPropertiesSet()
}
