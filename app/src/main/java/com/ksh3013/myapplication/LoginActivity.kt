package com.ksh3013.myapplication

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import android.os.Bundle
import android.os.Parcelable
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.graphics.toColorInt
import kotlinx.parcelize.Parcelize
import okhttp3.OkHttpClient
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import retrofit2.Callback
import retrofit2.Response

object UserInfo {
    var currentUser: LoginResponse? = null
}

@Parcelize
data class Follower(
    val id: Int,
    val username: String
): Parcelable
@Parcelize
data class LoginResponse(
    val id: Int,
    val username: String,
    val following: List<Follower>,
    val followers: List<Follower>
): Parcelable


data class LoginRequest(
    val id: Int,
    val password: String
)


interface MemberService {
    @POST("member")
    fun login(@Body request: LoginRequest): Call<LoginResponse>
}

class NetworkService private constructor() {
    companion object {
        @Volatile
        private var INSTANCE: NetworkService? = null

        fun getInstance(): NetworkService {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: NetworkService().also { INSTANCE = it }
            }
        }
    }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(Constants.BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val memberService: MemberService = retrofit.create(MemberService::class.java)
    // 기존 sttService도 여기에 포함
    val sttService: STTService = retrofit.create(STTService::class.java)
}


class LoginActivity : AppCompatActivity() {

    private val networkService = NetworkService.getInstance()

    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_login)
        // ... 기존 코드 ...

        val loginBtn = findViewById<Button>(R.id.login_btn)

        loginBtn.setOnClickListener {
            val idText = findViewById<EditText>(R.id.id_edittext_form).text.toString()
            val password = findViewById<EditText>(R.id.passwd_edittext_form).text.toString()

// 숫자 변환 예외 처리까지 넣기
            val id = try {
                idText.toInt()
            } catch (e: NumberFormatException) {
                Toast.makeText(this, "ID는 숫자로 입력해주세요.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val loginRequest = LoginRequest(id, password)
            sendLoginRequest(loginRequest)
        }
        }

    private fun sendLoginRequest(request: LoginRequest) {
        val call = networkService.memberService.login(request)

        call.enqueue(object : Callback<LoginResponse> {
            override fun onResponse(
                call: Call<LoginResponse>,
                response: Response<LoginResponse>
            ) {
                if (response.isSuccessful) {
                    val body = response.body()
                    if (body != null) {
                        Toast.makeText(this@LoginActivity, "로그인 성공", Toast.LENGTH_SHORT).show()
                        UserInfo.currentUser = body
                        // 토큰 저장 등 추가 작업 가능
                        startActivity(Intent(this@LoginActivity, MainActivity::class.java).apply {
                            putExtra("loginResponse", body)
                        })
                        finish()
                    } else {
                        Toast.makeText(
                            this@LoginActivity,
                            "로그인 실패: 알 수 없음",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } else {
                    Toast.makeText(
                        this@LoginActivity,
                        "서버 오류: ${response.code()}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            override fun onFailure(call: retrofit2.Call<LoginResponse>, t: Throwable) {
                Toast.makeText(this@LoginActivity, "네트워크 오류: ${t.message}", Toast.LENGTH_SHORT)
                    .show()
            }
        })


        val textView = findViewById<TextView>(R.id.textViewLogin)

        val text = textView.text.toString()
        val paint = textView.paint
        val width = paint.measureText(text)

        val shader = LinearGradient(
            0f, 0f, width, 0f,  // 시작 x, y / 끝 x, y (수평 방향)
            intArrayOf(
                "#FFFB90AA".toColorInt(),  // 시작 색상
                "#FFEFB2C2".toColorInt()   // 끝 색상
            ),
            null,
            Shader.TileMode.CLAMP
        )

        textView.paint.shader = shader
    }

}