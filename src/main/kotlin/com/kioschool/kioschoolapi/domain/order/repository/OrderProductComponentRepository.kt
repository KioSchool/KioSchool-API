package com.kioschool.kioschoolapi.domain.order.repository

import com.kioschool.kioschoolapi.domain.order.entity.OrderProductComponent
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface OrderProductComponentRepository : JpaRepository<OrderProductComponent, Long> {
    @Query("select c.orderProduct.id from OrderProductComponent c where c.id = :id")
    fun findOrderProductIdById(@Param("id") id: Long): Long?
}
