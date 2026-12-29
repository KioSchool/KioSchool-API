package com.kioschool.kioschoolapi.domain.benchmark.repository

import com.kioschool.kioschoolapi.domain.benchmark.entity.MenuPriceBenchmark
import org.springframework.data.jpa.repository.JpaRepository

interface MenuPriceBenchmarkRepository : JpaRepository<MenuPriceBenchmark, Long>
