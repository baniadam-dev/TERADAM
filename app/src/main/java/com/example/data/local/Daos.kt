package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HostDao {
    @Query("SELECT * FROM hosts ORDER BY COALESCE(lastConnectedAt, 0) DESC, createdAt DESC")
    fun observeAllHosts(): Flow<List<HostEntity>>

    @Query("SELECT * FROM hosts WHERE id = :id LIMIT 1")
    suspend fun getHostById(id: Long): HostEntity?

    @Query("SELECT * FROM hosts")
    suspend fun getAllHostsOnce(): List<HostEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHost(host: HostEntity): Long

    @Update
    suspend fun updateHost(host: HostEntity)

    @Query("UPDATE hosts SET lastConnectedAt = :timestamp WHERE id = :id")
    suspend fun updateLastConnected(id: Long, timestamp: Long)

    @Query("DELETE FROM hosts WHERE id = :id")
    suspend fun deleteHostById(id: Long)
}

@Dao
interface SshKeyDao {
    @Query("SELECT * FROM ssh_keys ORDER BY createdAt DESC")
    fun observeAllKeys(): Flow<List<SshKeyEntity>>

    @Query("SELECT * FROM ssh_keys WHERE id = :id LIMIT 1")
    suspend fun getKeyById(id: Long): SshKeyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertKey(key: SshKeyEntity): Long

    @Query("DELETE FROM ssh_keys WHERE id = :id")
    suspend fun deleteKeyById(id: Long)
}

@Dao
interface SnippetDao {
    @Query("SELECT * FROM snippets ORDER BY category ASC, title ASC")
    fun observeAllSnippets(): Flow<List<SnippetEntity>>

    @Query("SELECT COUNT(*) FROM snippets")
    suspend fun countSnippets(): Int

    @Query("SELECT * FROM snippets")
    suspend fun getAllSnippetsOnce(): List<SnippetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnippet(snippet: SnippetEntity): Long

    @Update
    suspend fun updateSnippet(snippet: SnippetEntity)

    @Query("DELETE FROM snippets WHERE id = :id")
    suspend fun deleteSnippetById(id: Long)
}

@Dao
interface PortForwardDao {
    @Query("SELECT * FROM port_forwards ORDER BY createdAt DESC")
    fun observeAllPortForwards(): Flow<List<PortForwardEntity>>

    @Query("SELECT * FROM port_forwards")
    suspend fun getAllPortForwardsOnce(): List<PortForwardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPortForward(rule: PortForwardEntity): Long

    @Update
    suspend fun updatePortForward(rule: PortForwardEntity)

    @Query("DELETE FROM port_forwards WHERE id = :id")
    suspend fun deletePortForwardById(id: Long)
}

@Dao
interface KnownHostDao {
    @Query("SELECT * FROM known_hosts ORDER BY trustedAt DESC")
    fun observeAllKnownHosts(): Flow<List<KnownHostEntity>>

    @Query("SELECT * FROM known_hosts WHERE hostPortKey = :hostPortKey LIMIT 1")
    suspend fun getByHostPortKey(hostPortKey: String): KnownHostEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKnownHost(knownHost: KnownHostEntity): Long

    @Query("DELETE FROM known_hosts WHERE id = :id")
    suspend fun deleteKnownHostById(id: Long)

    @Query("DELETE FROM known_hosts")
    suspend fun clearAllKnownHosts()
}
