package com.skyplus.shopping.data

import kotlinx.coroutines.flow.Flow

class StapleRepository(private val dao: StapleItemDao) {

    fun observe(householdId: String): Flow<List<StapleItem>> = dao.observe(householdId)

    suspend fun save(staple: StapleItem) = dao.upsert(staple)

    suspend fun remove(id: String) = dao.delete(id)
}
