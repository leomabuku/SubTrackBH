package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.SupportTicketDao
import com.leo.subtrackbh.core.data.local.entity.SupportTicketEntity
import kotlinx.coroutines.flow.Flow
import com.leo.subtrackbh.core.util.RecordIds

class SupportTicketRepository(private val supportTicketDao: SupportTicketDao) {
    fun getAllTickets(): Flow<List<SupportTicketEntity>> = supportTicketDao.getAll()

    fun getTicketsBySubscriber(subscriberId: Long): Flow<List<SupportTicketEntity>> =
        supportTicketDao.getBySubscriber(subscriberId)

    suspend fun getTicketById(id: Long) = supportTicketDao.getById(id)

    suspend fun insertTicket(ticket: SupportTicketEntity) =
        supportTicketDao.insert(ticket.copy(remoteId = ticket.remoteId ?: RecordIds.new("TICKET")))

    suspend fun updateTicket(ticket: SupportTicketEntity) = supportTicketDao.update(ticket)
}
