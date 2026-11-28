package com.dpa.sportpro

import com.dpa.sportpro.data.repository.SupabaseStorageRepositoryImpl
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class SupabaseStorageRepositoryTest {

    @Test
    fun supabaseConstantsAreCorrectlyConfigured() {
        assertEquals("https://hlbqygympxnckahjnqkp.supabase.co", SupabaseStorageRepositoryImpl.SUPABASE_URL)
        assertEquals("SportProIMG", SupabaseStorageRepositoryImpl.BUCKET_NAME)
        assertNotNull(SupabaseStorageRepositoryImpl.SUPABASE_ANON_KEY)
    }

    @Test
    fun repositoryInstanceInstantiatesWithoutException() = runBlocking {
        val repository = SupabaseStorageRepositoryImpl()
        assertNotNull(repository)
    }
}
