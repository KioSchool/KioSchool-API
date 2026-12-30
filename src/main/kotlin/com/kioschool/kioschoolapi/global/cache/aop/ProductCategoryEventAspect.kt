package com.kioschool.kioschoolapi.global.cache.aop

import com.kioschool.kioschoolapi.domain.product.entity.ProductCategory
import com.kioschool.kioschoolapi.domain.product.event.ProductCategoryUpdatedEvent
import com.kioschool.kioschoolapi.global.aspect.WITHIN_APP
import org.aspectj.lang.annotation.AfterReturning
import org.aspectj.lang.annotation.Aspect
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Component

@Aspect
@Component
class ProductCategoryEventAspect(
    private val eventPublisher: ApplicationEventPublisher
) {

    @AfterReturning(
        pointcut = "$WITHIN_APP && @annotation(com.kioschool.kioschoolapi.global.cache.annotation.ProductCategoryUpdateEvent)",
        returning = "productCategory"
    )
    fun handleProductCategoryUpdate(productCategory: ProductCategory) {
        eventPublisher.publishEvent(ProductCategoryUpdatedEvent(productCategory.workspace.id))
    }

    @AfterReturning(
        pointcut = "$WITHIN_APP && @annotation(com.kioschool.kioschoolapi.global.cache.annotation.ProductCategoriesUpdateEvent)",
        returning = "productCategories"
    )
    fun handleProductCategoryUpdateList(productCategories: List<ProductCategory>) {
        if (productCategories.isNotEmpty()) {
            val workspaceId = productCategories.first().workspace.id
            eventPublisher.publishEvent(ProductCategoryUpdatedEvent(workspaceId))
        }
    }
}
