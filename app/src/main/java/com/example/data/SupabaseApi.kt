package com.example.data

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Query

interface SupabaseApi {
    // Base Profile
    @GET("base_profile")
    suspend fun getProfiles(
        @Query("select") select: String = "*",
        @Query("id") idFilter: String = "eq.1"
    ): List<SupabaseProfileDto>

    @POST("base_profile")
    suspend fun upsertProfile(
        @Body profile: SupabaseProfileDto,
        @Header("Prefer") prefer: String = "resolution=merge-duplicates,return=representation"
    ): List<SupabaseProfileDto>

    // Members
    @GET("members")
    suspend fun getMembers(
        @Query("select") select: String = "*",
        @Query("order") order: String = "created_at.desc"
    ): List<SupabaseMemberDto>

    @POST("members")
    suspend fun createMember(
        @Body member: SupabaseMemberDto,
        @Header("Prefer") prefer: String = "return=representation"
    ): List<SupabaseMemberDto>

    @PATCH("members")
    suspend fun updateMember(
        @Query("id") idFilter: String,
        @Body member: SupabaseMemberDto,
        @Header("Prefer") prefer: String = "return=representation"
    ): List<SupabaseMemberDto>

    @DELETE("members")
    suspend fun deleteMember(
        @Query("id") idFilter: String
    )

    // Programs
    @GET("programs")
    suspend fun getPrograms(
        @Query("select") select: String = "*",
        @Query("order") order: String = "created_at.desc"
    ): List<SupabaseProgramDto>

    @POST("programs")
    suspend fun createProgram(
        @Body program: SupabaseProgramDto,
        @Header("Prefer") prefer: String = "return=representation"
    ): List<SupabaseProgramDto>

    @PATCH("programs")
    suspend fun updateProgram(
        @Query("id") idFilter: String,
        @Body program: SupabaseProgramDto,
        @Header("Prefer") prefer: String = "return=representation"
    ): List<SupabaseProgramDto>

    @DELETE("programs")
    suspend fun deleteProgram(
        @Query("id") idFilter: String
    )

    // Program Registrations
    @GET("program_registrations")
    suspend fun getRegistrations(
        @Query("select") select: String = "*",
        @Query("order") order: String = "registered_at.desc"
    ): List<SupabaseRegistrationDto>

    @POST("program_registrations")
    suspend fun createRegistration(
        @Body registration: SupabaseRegistrationDto,
        @Header("Prefer") prefer: String = "return=representation"
    ): List<SupabaseRegistrationDto>

    @DELETE("program_registrations")
    suspend fun deleteRegistration(
        @Query("id") idFilter: String
    )

    @DELETE("program_registrations")
    suspend fun deleteRegistrationByProgramAndMember(
        @Query("program_id") programIdFilter: String,
        @Query("member_id") memberIdFilter: String
    )

    // Shifts
    @GET("shifts")
    suspend fun getShifts(
        @Query("select") select: String = "*",
        @Query("order") order: String = "created_at.desc"
    ): List<SupabaseShiftDto>

    @POST("shifts")
    suspend fun createShift(
        @Body shift: SupabaseShiftDto,
        @Header("Prefer") prefer: String = "return=representation"
    ): List<SupabaseShiftDto>

    @PATCH("shifts")
    suspend fun updateShift(
        @Query("id") idFilter: String,
        @Body shift: SupabaseShiftDto,
        @Header("Prefer") prefer: String = "return=representation"
    ): List<SupabaseShiftDto>

    @DELETE("shifts")
    suspend fun deleteShift(
        @Query("id") idFilter: String
    )

    // Notices
    @GET("notices")
    suspend fun getNotices(
        @Query("select") select: String = "*",
        @Query("order") order: String = "pinned.desc,created_at.desc"
    ): List<SupabaseNoticeDto>

    @POST("notices")
    suspend fun createNotice(
        @Body notice: SupabaseNoticeDto,
        @Header("Prefer") prefer: String = "return=representation"
    ): List<SupabaseNoticeDto>

    @PATCH("notices")
    suspend fun updateNotice(
        @Query("id") idFilter: String,
        @Body notice: SupabaseNoticeDto,
        @Header("Prefer") prefer: String = "return=representation"
    ): List<SupabaseNoticeDto>

    @DELETE("notices")
    suspend fun deleteNotice(
        @Query("id") idFilter: String
    )
}
