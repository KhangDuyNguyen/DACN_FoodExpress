package vn.hutech.foodexpress.customer.auth

import android.content.Context
import android.util.AtomicFile
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileNotFoundException
import javax.inject.Inject
import javax.inject.Singleton

interface CustomerTokenStore {
    fun readToken(): String?
    fun saveToken(token: String)
    fun clear()
}

/** Luu JWT cua khach trong bo nho rieng cua app, khong backup/chuyen may (giong DriverSessionStore). */
@Singleton
class CustomerSessionStore @Inject constructor(@ApplicationContext context: Context) : CustomerTokenStore {
    private val tokenFile = AtomicFile(File(context.noBackupFilesDir, "customer_session"))

    override fun readToken(): String? = try {
        tokenFile.openRead().bufferedReader(Charsets.UTF_8).use { it.readText() }.takeIf { it.isNotBlank() }
    } catch (error: FileNotFoundException) {
        if (tokenFile.baseFile.exists() || File(tokenFile.baseFile.path + ".bak").exists()) throw error
        null
    }

    override fun saveToken(token: String) {
        val stream = tokenFile.startWrite()
        try {
            stream.write(token.toByteArray(Charsets.UTF_8))
            tokenFile.finishWrite(stream)
        } catch (error: Exception) {
            tokenFile.failWrite(stream)
            throw error
        }
    }

    override fun clear() {
        tokenFile.delete()
    }
}
