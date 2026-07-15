package com.leo.subtrackbh.domain.usecase

import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.repository.SubscriberRepository

class UpdateSubscriberUseCase(private val repository: SubscriberRepository) {
    suspend operator fun invoke(subscriber: SubscriberEntity) = repository.updateSubscriber(subscriber)
}
