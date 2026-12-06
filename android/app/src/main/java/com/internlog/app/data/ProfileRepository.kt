package com.internlog.app.data

class ProfileRepository(private val api: ApiService) {
    suspend fun getProfile(): Result<ProfileData> =
        safeApiCall { api.getProfile() }.mapSuspend { it.requireData() }

    suspend fun saveProfile(request: ProfileUpsertRequest): Result<ProfileData> =
        safeApiCall { api.upsertProfile(request) }.mapSuspend { it.requireData() }

    suspend fun getUserProfile(): Result<UserProfileData> =
        safeApiCall { api.getUserProfile() }.mapSuspend { it.requireData() }

    suspend fun updateUserProfile(request: UserProfileUpdateRequest): Result<UserDto> =
        safeApiCall { api.updateUserProfile(request) }.mapSuspend { it.requireData().user }
}
