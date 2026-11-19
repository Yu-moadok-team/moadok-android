//구글 로그인/해제/메일 조회

package com.moadok.data.mail

import android.content.Context
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.gmail.Gmail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MailAuthManager(private val context: Context) {

    private val readonlyScope = Scope(SCOPE_URL)

    private val signInOptions = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
        .requestEmail()
        .requestScopes(readonlyScope)
        .build()

    val signInClient = GoogleSignIn.getClient(context, signInOptions)

    /** 현재 연동 여부 */
    fun isLinked(): Boolean {
        val account = GoogleSignIn.getLastSignedInAccount(context) ?: return false
        return GoogleSignIn.hasPermissions(account, readonlyScope)
    }

    /** 연동 해제: 서버 쪽 권한까지 회수 */
    fun unlink(onComplete: (Boolean) -> Unit) {
        signInClient.revokeAccess().addOnCompleteListener { onComplete(it.isSuccessful) }
    }

    /** 메일 ID 목록 조회 (연동 해제 상태면 빈 리스트) */
    /** 연동돼 있으면 Gmail 클라이언트, 아니면 null */
    fun buildGmail(): Gmail? {
        val account = GoogleSignIn.getLastSignedInAccount(context) ?: return null
        if (!GoogleSignIn.hasPermissions(account, readonlyScope)) return null

        val credential = GoogleAccountCredential.usingOAuth2(context, listOf(SCOPE_URL))
            .apply { selectedAccount = account.account }

        return Gmail.Builder(
            NetHttpTransport(),
            GsonFactory.getDefaultInstance(),
            credential
        ).setApplicationName("Moadok").build()
    }

    suspend fun fetchMailIds(max: Long = 10): List<String> = withContext(Dispatchers.IO) {
        val gmail = buildGmail() ?: return@withContext emptyList()
        gmail.users().messages().list("me").setMaxResults(max).execute()
            .messages?.map { it.id } ?: emptyList()
    }

    companion object {
        const val SCOPE_URL = "https://www.googleapis.com/auth/gmail.readonly"
    }
}