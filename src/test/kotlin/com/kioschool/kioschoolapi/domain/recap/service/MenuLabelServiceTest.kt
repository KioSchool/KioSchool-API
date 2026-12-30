package com.kioschool.kioschoolapi.domain.recap.service

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.kioschool.kioschoolapi.domain.recap.dto.MenuLabelDto
import com.kioschool.kioschoolapi.domain.recap.dto.RecapMenuKey
import com.kioschool.kioschoolapi.domain.recap.repository.MenuLabelRepository
import com.kioschool.kioschoolapi.factory.newH2EntityManagerFactory
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory

class MenuLabelServiceTest : DescribeSpec({
    val factoryBean = newH2EntityManagerFactory("menu-label-service")
    val entityManager = factoryBean.`object`!!.createEntityManager()
    val repository = JpaRepositoryFactory(entityManager).getRepository(MenuLabelRepository::class.java)
    val mapper = jacksonObjectMapper()
    val sut = MenuLabelService(repository, mapper)

    beforeEach { entityManager.transaction.begin() }
    afterEach {
        entityManager.transaction.rollback()
        entityManager.clear()
    }
    afterSpec {
        entityManager.close()
        factoryBean.destroy()
    }

    fun label(name: String, description: String, json: String) = MenuLabelDto(name, description, mapper.readTree(json))

    it("이름과 설명이 모두 같은 메뉴의 답만 준다") {
        sut.save(listOf(label("파전", "", """{"그림":"pajeon"}"""), label("파전", "해물", """{"그림":"seafood"}""")))

        sut.find(listOf(RecapMenuKey("파전", "해물"), RecapMenuKey("콘치즈", ""))) shouldBe
            listOf(label("파전", "해물", """{"그림":"seafood"}"""))
        sut.find(emptyList()) shouldBe emptyList()
    }

    it("나중에 온 답은 앞의 답에 더한다") {
        sut.save(listOf(label("파전", "", """{"그림":"pajeon"}""")))
        sut.save(listOf(label("파전", "", """{"생김새":"노란 전"}""")))

        sut.find(listOf(RecapMenuKey("파전", ""))) shouldBe
            listOf(label("파전", "", """{"그림":"pajeon","생김새":"노란 전"}"""))
        repository.count() shouldBe 1
    }
})
