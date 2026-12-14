package com.kioschool.kioschoolapi.global.cache.listener

import com.kioschool.kioschoolapi.domain.product.event.ProductCategoryUpdatedEvent
import com.kioschool.kioschoolapi.global.cache.constant.CacheNames
import org.springframework.cache.CacheManager
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

// 커밋 전에 비우면 그 사이 들어온 조회가 커밋 전 값을 다시 캐시에 넣어 TTL까지 남는다. 그래서 커밋 뒤에 비운다.
// 상품 저장처럼 트랜잭션 밖에서 나오는 이벤트도 있어서 fallbackExecution으로 그때는 바로 비운다.
@Component
class ProductCategoryCacheEvictListener(
    private val cacheManager: CacheManager
) {

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    fun handleProductCategoryUpdate(event: ProductCategoryUpdatedEvent) {
        cacheManager.getCache(CacheNames.PRODUCT_CATEGORIES)?.evict(event.workspaceId)
    }
}
