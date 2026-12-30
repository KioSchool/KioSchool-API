package com.kioschool.kioschoolapi.domain.product.repository

import com.kioschool.kioschoolapi.domain.menuname.dto.MenuNameCandidate
import com.kioschool.kioschoolapi.domain.product.entity.Product
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.LocalDateTime

@Repository
interface ProductRepository : JpaRepository<Product, Long> {
    fun countByWorkspaceIdAndProductCategoryId(workspaceId: Long, productCategoryId: Long): Long
    fun findAllByIdInAndWorkspaceId(productIds: List<Long>, workspaceId: Long): List<Product>
    fun findAllByWorkspaceIdOrderById(workspaceId: Long): List<Product>

    /** 숨긴 상품도 전에 팔았을 수 있어 넣는다. */
    @Query(
        """
        SELECT DISTINCT new com.kioschool.kioschoolapi.domain.menuname.dto.MenuNameCandidate(p.name, p.price)
        FROM Product p
        WHERE p.updatedAt >= :since
    """
    )
    fun findMenuNamesUpdatedSince(@Param("since") since: LocalDateTime): List<MenuNameCandidate>
}