package com.example.chs.data

import com.example.chs.data.local.ProfileDao
import com.example.chs.data.local.ProfileEntity
import com.example.chs.data.local.toModel
import com.example.chs.model.Profile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

/** Profilurile si profilul selectat (acelasi in toate ecranele). */
class ProfileRepository(
    private val dao: ProfileDao,
    private val preferences: UserPreferencesRepository,
) {
    val profiles: Flow<List<Profile>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    /** Daca profilul salvat nu mai exista, revenim la primul. */
    val selectedProfile: Flow<Profile> = combine(
        profiles.filter { it.isNotEmpty() },
        preferences.selectedProfileId,
    ) { list, id -> list.firstOrNull { it.id == id } ?: list.first() }
        .distinctUntilChanged()

    suspend fun select(profile: Profile) = preferences.setSelectedProfileId(profile.id)

    /** Adauga un profil si il selecteaza. */
    suspend fun add(name: String, age: Int?, description: String): Long {
        val id = dao.insert(ProfileEntity(name = name, age = age, description = description))
        preferences.setSelectedProfileId(id)
        return id
    }

    suspend fun rename(profile: Profile, name: String) = dao.rename(profile.id, name.trim())
}
