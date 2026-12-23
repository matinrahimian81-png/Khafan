package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BasijDao {
    // Members
    @Query("SELECT * FROM members ORDER BY createdAt DESC")
    fun observeMembers(): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members")
    suspend fun getAllMembersOnce(): List<MemberEntity>

    @Query("SELECT * FROM members WHERE LOWER(accessAddress) = LOWER(:address) LIMIT 1")
    suspend fun findMemberByAccessAddress(address: String): MemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: MemberEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMembers(members: List<MemberEntity>)

    @Update
    suspend fun updateMember(member: MemberEntity)

    @Delete
    suspend fun deleteMember(member: MemberEntity)

    @Query("SELECT COUNT(*) FROM members")
    suspend fun countMembers(): Int

    @Query("DELETE FROM members")
    suspend fun clearMembers()

    // Programs
    @Query("SELECT * FROM programs ORDER BY createdAt DESC")
    fun observePrograms(): Flow<List<ProgramEntity>>

    @Query("SELECT * FROM programs")
    suspend fun getAllProgramsOnce(): List<ProgramEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgram(program: ProgramEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrograms(programs: List<ProgramEntity>)

    @Update
    suspend fun updateProgram(program: ProgramEntity)

    @Delete
    suspend fun deleteProgram(program: ProgramEntity)

    @Query("SELECT COUNT(*) FROM programs")
    suspend fun countPrograms(): Int

    @Query("DELETE FROM programs")
    suspend fun clearPrograms()

    // Shifts
    @Query("SELECT * FROM shifts ORDER BY createdAt DESC")
    fun observeShifts(): Flow<List<ShiftEntity>>

    @Query("SELECT * FROM shifts")
    suspend fun getAllShiftsOnce(): List<ShiftEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShift(shift: ShiftEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShifts(shifts: List<ShiftEntity>)

    @Update
    suspend fun updateShift(shift: ShiftEntity)

    @Delete
    suspend fun deleteShift(shift: ShiftEntity)

    @Query("SELECT COUNT(*) FROM shifts")
    suspend fun countShifts(): Int

    @Query("DELETE FROM shifts")
    suspend fun clearShifts()

    // Notices
    @Query("SELECT * FROM notices ORDER BY pinned DESC, createdAt DESC")
    fun observeNotices(): Flow<List<NoticeEntity>>

    @Query("SELECT * FROM notices")
    suspend fun getAllNoticesOnce(): List<NoticeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotice(notice: NoticeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotices(notices: List<NoticeEntity>)

    @Update
    suspend fun updateNotice(notice: NoticeEntity)

    @Delete
    suspend fun deleteNotice(notice: NoticeEntity)

    @Query("SELECT COUNT(*) FROM notices")
    suspend fun countNotices(): Int

    @Query("DELETE FROM notices")
    suspend fun clearNotices()

    // Base Profile
    @Query("SELECT * FROM base_profile WHERE id = 1")
    fun observeProfile(): Flow<BaseProfileEntity?>

    @Query("SELECT * FROM base_profile WHERE id = 1 LIMIT 1")
    suspend fun getProfileOnce(): BaseProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: BaseProfileEntity)

    @Query("SELECT COUNT(*) FROM base_profile")
    suspend fun countProfiles(): Int
}
