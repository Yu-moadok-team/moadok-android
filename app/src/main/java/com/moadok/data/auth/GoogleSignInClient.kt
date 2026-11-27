package com.moadok.data.auth

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.moadok.BuildConfig
import kotlinx.coroutines.CancellationException

/**
 * FN-02 Google 로그인 1단계: Google 계정을 골라 ID 토큰을 받아요.
 * 2단계(서버 로그인)는 AuthRepository.signInWithGoogle(idToken) 이 처리해요.
 *
 * - ID 토큰의 audience = 웹 클라이언트 ID. 서버(GoogleIdentityVerifier)가 같은 값으로 검증해요.
 * - Android OAuth 클라이언트(패키지명 + SHA-1)도 같은 Cloud 프로젝트에 있어야 해요. 없으면 실패해요.
 * - Gmail 연동(MailAuthManager)과는 별개예요. 여기서는 로그인용 기본 정보(이메일·이름)만 받아요.
 */
class GoogleSignInClient(private val webClientId: String = BuildConfig.GOOGLE_WEB_CLIENT_ID) {

    sealed interface Result {
        data class Success(val idToken: String, val email: String, val displayName: String?) : Result
        data object Cancelled : Result
        data class Failure(val message: String) : Result
    }

    /** 계정 선택 창을 띄우므로 Activity context 를 넘겨야 해요 */
    suspend fun signIn(activityContext: Context): Result {
        if (webClientId.isBlank()) {
            return Result.Failure("Google 로그인 설정이 없어요 (local.properties 의 moadok.googleWebClientId)")
        }
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).build())
            .build()

        return try {
            val credential = CredentialManager.create(activityContext)
                .getCredential(activityContext, request)
                .credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val google = GoogleIdTokenCredential.createFrom(credential.data)
                Result.Success(google.idToken, google.id, google.displayName)
            } else {
                Result.Failure("지원하지 않는 로그인 방식이에요")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Result.Cancelled
        } catch (e: NoCredentialException) {
            Log.e(TAG, "사용할 수 있는 Google 계정 없음", e)
            Result.Failure("기기에 Google 계정이 없어요. 설정에서 계정을 추가해 주세요")
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(TAG, "ID 토큰 파싱 실패", e)
            Result.Failure("Google 로그인 정보를 읽지 못했어요")
        } catch (e: GetCredentialException) {
            // 패키지명/SHA-1 불일치, 클라이언트 ID 오타 등은 여기로 와요. 로그의 type/message 확인
            Log.e(TAG, "Google 로그인 실패 type=${e.type}", e)
            Result.Failure("Google 로그인에 실패했어요. 잠시 후 다시 시도해 주세요")
        }
    }

    private companion object {
        const val TAG = "GoogleSignIn"
    }
}
