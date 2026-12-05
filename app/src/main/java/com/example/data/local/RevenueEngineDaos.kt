package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RevProductDao {
    @Query("SELECT * FROM rev_products ORDER BY priceCents ASC")
    fun observeAll(): Flow<List<RevProductEntity>>

    @Query("SELECT * FROM rev_products WHERE productId = :id LIMIT 1")
    suspend fun getById(id: String): RevProductEntity?

    @Query("SELECT * FROM rev_products ORDER BY priceCents ASC")
    suspend fun getAllOnce(): List<RevProductEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(items: List<RevProductEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: RevProductEntity)
}

@Dao
interface RevCustomerDao {
    @Query("SELECT * FROM rev_customers ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<RevCustomerEntity>>

    @Query("SELECT * FROM rev_customers WHERE customerId = :id LIMIT 1")
    suspend fun getById(id: String): RevCustomerEntity?

    @Query("SELECT * FROM rev_customers WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun findByEmail(email: String): RevCustomerEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: RevCustomerEntity)

    @Update
    suspend fun update(item: RevCustomerEntity)
}

@Dao
interface RevLeadDao {
    @Query("SELECT * FROM rev_leads ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<RevLeadEntity>>

    @Query("SELECT * FROM rev_leads WHERE leadId = :id LIMIT 1")
    suspend fun getById(id: String): RevLeadEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: RevLeadEntity)

    @Update
    suspend fun update(item: RevLeadEntity)
}

@Dao
interface RevAppointmentDao {
    @Query("SELECT * FROM rev_appointments ORDER BY scheduledAtMs ASC")
    fun observeAll(): Flow<List<RevAppointmentEntity>>

    @Query("SELECT * FROM rev_appointments WHERE appointmentId = :id LIMIT 1")
    suspend fun getById(id: String): RevAppointmentEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: RevAppointmentEntity)

    @Update
    suspend fun update(item: RevAppointmentEntity)
}

@Dao
interface RevOrderDao {
    @Query("SELECT * FROM rev_orders ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<RevOrderEntity>>

    @Query("SELECT * FROM rev_orders WHERE orderId = :id LIMIT 1")
    suspend fun getById(id: String): RevOrderEntity?

    @Query("SELECT * FROM rev_orders WHERE idempotencyKey = :key LIMIT 1")
    suspend fun findByIdempotencyKey(key: String): RevOrderEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: RevOrderEntity)

    @Update
    suspend fun update(item: RevOrderEntity)
}

@Dao
interface RevSubscriptionDao {
    @Query("SELECT * FROM rev_subscriptions ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<RevSubscriptionEntity>>

    @Query("SELECT * FROM rev_subscriptions WHERE subscriptionId = :id LIMIT 1")
    suspend fun getById(id: String): RevSubscriptionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: RevSubscriptionEntity)

    @Update
    suspend fun update(item: RevSubscriptionEntity)
}

@Dao
interface RevPaymentDao {
    @Query("SELECT * FROM rev_payments ORDER BY capturedAtMs DESC")
    fun observeAll(): Flow<List<RevPaymentEntity>>

    @Query("SELECT * FROM rev_payments ORDER BY capturedAtMs DESC")
    suspend fun getAllOnce(): List<RevPaymentEntity>

    @Query("SELECT * FROM rev_payments WHERE paymentId = :id LIMIT 1")
    suspend fun getById(id: String): RevPaymentEntity?

    @Query("SELECT * FROM rev_payments WHERE webhookEventId = :eventId LIMIT 1")
    suspend fun findByWebhookEventId(eventId: String): RevPaymentEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: RevPaymentEntity)

    @Update
    suspend fun update(item: RevPaymentEntity)
}

@Dao
interface RevRefundDao {
    @Query("SELECT * FROM rev_refunds ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<RevRefundEntity>>

    @Query("SELECT * FROM rev_refunds WHERE refundId = :id LIMIT 1")
    suspend fun getById(id: String): RevRefundEntity?

    @Query("SELECT COALESCE(SUM(amountCents), 0) FROM rev_refunds WHERE paymentId = :paymentId AND status = 'EXECUTED'")
    suspend fun sumExecutedRefundsForPayment(paymentId: String): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: RevRefundEntity)

    @Update
    suspend fun update(item: RevRefundEntity)
}

@Dao
interface RevSupportTicketDao {
    @Query("SELECT * FROM rev_support_tickets ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<RevSupportTicketEntity>>

    @Query("SELECT * FROM rev_support_tickets WHERE ticketId = :id LIMIT 1")
    suspend fun getById(id: String): RevSupportTicketEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: RevSupportTicketEntity)

    @Update
    suspend fun update(item: RevSupportTicketEntity)
}

@Dao
interface RevWebhookEventDao {
    @Query("SELECT * FROM rev_webhook_events ORDER BY receivedAtMs DESC LIMIT 100")
    fun observeRecent(): Flow<List<RevWebhookEventEntity>>

    @Query("SELECT * FROM rev_webhook_events WHERE eventId = :eventId LIMIT 1")
    suspend fun getById(eventId: String): RevWebhookEventEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: RevWebhookEventEntity)
}
