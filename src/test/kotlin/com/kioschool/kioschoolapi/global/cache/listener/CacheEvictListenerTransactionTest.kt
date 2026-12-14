package com.kioschool.kioschoolapi.global.cache.listener

import com.kioschool.kioschoolapi.domain.order.event.OrderUpdatedEvent
import com.kioschool.kioschoolapi.domain.product.event.ProductCategoryUpdatedEvent
import com.kioschool.kioschoolapi.domain.product.event.ProductUpdatedEvent
import com.kioschool.kioschoolapi.domain.workspace.event.WorkspaceUpdatedEvent
import com.kioschool.kioschoolapi.global.cache.constant.CacheNames
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import org.springframework.cache.CacheManager
import org.springframework.cache.concurrent.ConcurrentMapCacheManager
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.annotation.EnableTransactionManagement
import org.springframework.transaction.support.AbstractPlatformTransactionManager
import org.springframework.transaction.support.DefaultTransactionStatus
import org.springframework.transaction.support.TransactionTemplate

// 커밋 전에 캐시를 비우면, 그 사이 들어온 조회가 커밋 전 값을 다시 캐시에 넣어 TTL까지 남는다.
// (예: 운영진이 결제 확인을 눌렀는데 손님 대기 화면이 옛 상태에 머묾)
// @EnableAsync 없이 띄워 리스너가 같은 스레드에서 돌게 해서, 언제 비우는지를 순서대로 확인한다.
class CacheEvictListenerTransactionTest : DescribeSpec({
    data class Case(val name: String, val event: Any, val cacheName: String, val key: Long)

    val cases = listOf(
        Case("주문 저장 → orders", OrderUpdatedEvent(10L), CacheNames.ORDERS, 10L),
        Case("상품 저장 → products", ProductUpdatedEvent(1L), CacheNames.PRODUCTS, 1L),
        Case("상품 저장 → workspaces", ProductUpdatedEvent(1L), CacheNames.WORKSPACES, 1L),
        Case("카테고리 저장 → product-categories", ProductCategoryUpdatedEvent(1L), CacheNames.PRODUCT_CATEGORIES, 1L),
        Case("주점 저장 → workspaces", WorkspaceUpdatedEvent(1L), CacheNames.WORKSPACES, 1L),
    )

    lateinit var context: AnnotationConfigApplicationContext

    beforeTest {
        context = AnnotationConfigApplicationContext().apply {
            register(CacheEvictListenerTestConfiguration::class.java)
            register(
                OrderCacheEvictListener::class.java,
                ProductCacheEvictListener::class.java,
                ProductCategoryCacheEvictListener::class.java,
                WorkspaceCacheEvictListener::class.java,
            )
            refresh()
        }
    }

    afterTest { context.close() }

    describe("캐시 비우기 리스너") {
        cases.forEach { case ->
            it("${case.name}: 트랜잭션 안에서 나온 이벤트는 커밋 뒤에 비운다") {
                val cache = context.getBean(CacheManager::class.java).getCache(case.cacheName)!!
                cache.put(case.key, "old")

                TransactionTemplate(context.getBean(PlatformTransactionManager::class.java)).executeWithoutResult {
                    context.publishEvent(case.event)
                    cache.get(case.key).shouldNotBeNull()
                }

                cache.get(case.key).shouldBeNull()
            }

            // 상품 저장처럼 트랜잭션 밖에서 이벤트가 나오는 곳이 있다. 이때도 비워야 한다.
            it("${case.name}: 트랜잭션 밖에서 나온 이벤트는 바로 비운다") {
                val cache = context.getBean(CacheManager::class.java).getCache(case.cacheName)!!
                cache.put(case.key, "old")

                context.publishEvent(case.event)

                cache.get(case.key).shouldBeNull()
            }
        }
    }
})

@Configuration
@EnableTransactionManagement
class CacheEvictListenerTestConfiguration {
    @Bean
    fun cacheManager(): CacheManager = ConcurrentMapCacheManager(*CacheNames.ALL.toTypedArray())

    @Bean
    fun transactionManager(): PlatformTransactionManager = NoOpTransactionManager()
}

// DB 없이 트랜잭션 동기화(커밋 뒤 콜백)만 돌리는 관리자
private class NoOpTransactionManager : AbstractPlatformTransactionManager() {
    override fun doGetTransaction(): Any = Any()
    override fun doBegin(transaction: Any, definition: TransactionDefinition) = Unit
    override fun doCommit(status: DefaultTransactionStatus) = Unit
    override fun doRollback(status: DefaultTransactionStatus) = Unit
}
