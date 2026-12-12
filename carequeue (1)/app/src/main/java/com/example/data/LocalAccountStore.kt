package com.example.data

import android.content.Context
import com.example.model.PatientType
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

data class CreatedAdminAccount(
    val staffName: String,
    val companyId: String,
    val passwordHash: String
)

data class CreatedPatientAccount(
    val fullName: String,
    val username: String,
    val passwordHash: String,
    val patientType: PatientType,
    val idNumber: String?,
    val idPhotoPreview: String?,
    val idPhotoName: String?,
    val contactNumber: String?
)

class LocalAccountStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveAdminAccount(staffName: String, companyId: String, rawPassword: String): CreatedAdminAccount {
        val cleanId = companyId.trim().uppercase()
        val cleanName = staffName.trim()
        val account = CreatedAdminAccount(
            staffName = cleanName,
            companyId = cleanId,
            passwordHash = hashPassword(rawPassword)
        )
        val current = getAdminAccounts().filterNot { it.companyId.equals(cleanId, ignoreCase = true) } + account
        val array = JSONArray()
        current.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("staffName", item.staffName)
                    put("companyId", item.companyId)
                    put("passwordHash", item.passwordHash)
                }
            )
        }
        prefs.edit().putString(KEY_ADMINS, array.toString()).apply()
        return account
    }

    fun getAdminAccounts(): List<CreatedAdminAccount> {
        val raw = prefs.getString(KEY_ADMINS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        CreatedAdminAccount(
                            staffName = obj.optString("staffName"),
                            companyId = obj.optString("companyId"),
                            passwordHash = obj.optString("passwordHash")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun findAdminByCompanyId(companyId: String): CreatedAdminAccount? {
        val clean = companyId.trim()
        return getAdminAccounts().firstOrNull { it.companyId.equals(clean, ignoreCase = true) }
    }

    fun verifyAdminPassword(account: CreatedAdminAccount, rawPassword: String): Boolean =
        account.passwordHash == hashPassword(rawPassword)

    fun savePatientAccount(
        fullName: String,
        username: String,
        rawPassword: String,
        patientType: PatientType,
        idNumber: String?,
        idPhotoPreview: String?,
        idPhotoName: String?,
        contactNumber: String?
    ): CreatedPatientAccount {
        val cleanUser = username.trim().lowercase()
        val account = CreatedPatientAccount(
            fullName = fullName.trim(),
            username = cleanUser,
            passwordHash = hashPassword(rawPassword),
            patientType = patientType,
            idNumber = idNumber?.trim()?.uppercase()?.takeIf { it.isNotEmpty() },
            idPhotoPreview = idPhotoPreview?.takeIf { it.isNotEmpty() },
            idPhotoName = idPhotoName?.takeIf { it.isNotEmpty() },
            contactNumber = contactNumber?.trim()?.takeIf { it.isNotEmpty() }
        )
        val current = getPatientAccounts().filterNot { it.username.equals(cleanUser, ignoreCase = true) } + account
        val array = JSONArray()
        current.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("fullName", item.fullName)
                    put("username", item.username)
                    put("passwordHash", item.passwordHash)
                    put("patientType", item.patientType.name)
                    put("idNumber", item.idNumber ?: "")
                    put("idPhotoPreview", item.idPhotoPreview ?: "")
                    put("idPhotoName", item.idPhotoName ?: "")
                    put("contactNumber", item.contactNumber ?: "")
                }
            )
        }
        prefs.edit().putString(KEY_PATIENTS, array.toString()).apply()
        return account
    }

    fun getPatientAccounts(): List<CreatedPatientAccount> {
        val raw = prefs.getString(KEY_PATIENTS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        CreatedPatientAccount(
                            fullName = obj.optString("fullName"),
                            username = obj.optString("username"),
                            passwordHash = obj.optString("passwordHash"),
                            patientType = PatientType.fromRaw(obj.optString("patientType")),
                            idNumber = obj.optString("idNumber").takeIf { it.isNotBlank() },
                            idPhotoPreview = obj.optString("idPhotoPreview").takeIf { it.isNotBlank() },
                            idPhotoName = obj.optString("idPhotoName").takeIf { it.isNotBlank() },
                            contactNumber = obj.optString("contactNumber").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun findPatientByLogin(identifier: String): CreatedPatientAccount? {
        val clean = identifier.trim()
        return getPatientAccounts().firstOrNull {
            it.username.equals(clean, ignoreCase = true) ||
                it.fullName.equals(clean, ignoreCase = true)
        }
    }

    fun verifyPatientPassword(account: CreatedPatientAccount, rawPassword: String): Boolean =
        account.passwordHash == hashPassword(rawPassword)

    private fun hashPassword(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val PREFS_NAME = "carequeue_accounts_prefs"
        const val KEY_ADMINS = "created_admins"
        const val KEY_PATIENTS = "created_patients"
    }
}
