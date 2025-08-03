package com.ksh3013.myapplication

import android.annotation.SuppressLint
import android.content.Intent
import android.media.MediaPlayer
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.*
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import java.io.File
import java.util.concurrent.TimeUnit
import retrofit2.http.Body

// 상수 관리
object Constants {
    const val BASE_URL = "http://10.10.6.11:9000/"
    const val DEFAULT_USER_ID = "123"
    const val DEFAULT_RECEIVER_ID = "456"
    const val MEDIA_TYPE_AUDIO = "audio/m4a"
    const val MEDIA_TYPE_TEXT = "text/plain"
    const val CONNECTION_TIMEOUT = 30L
    const val READ_TIMEOUT = 120L // STT는 시간이 오래 걸릴 수 있음
    const val WRITE_TIMEOUT = 60L
    const val MAX_FILE_SIZE = 10 * 1024 * 1024L // 10MB 제한
}

// Retrofit 인터페이스 정의
interface STTService {
    @Multipart
    @POST("/audio")
    suspend fun postAudio(
        @Part file: MultipartBody.Part,
        @Part("id") id: RequestBody,
        @Part("recieverId") recieverId: RequestBody,
        @Part("text") text: RequestBody,
        @Part("title") title: RequestBody,
        @Part("processText") processText: RequestBody
    ): Response<STTResultResponse>@Multipart

    @POST("/audio/text")
    suspend fun uploadAudio(
        @Part file: MultipartBody.Part
    ): Response<TextResultResponse>

    @POST("/audio/recommend/text")
    suspend fun recommendText(
        @Body body: RecommendRequest
    ): Response<RecommendTextResponse>
}

data class TextResultResponse(
    val result: String
)
data class RecommendRequest(
    val text: String,
    val target: String,
    val instruction: String
)
data class RecommendTextResponse(
    val processed_content: String
)

// 응답 데이터 클래스
data class STTResponse(
    val text: String,
    val success: Boolean = true,
    val message: String = ""
)

data class STTResultResponse(
    val result: String
)




private val okHttpClient = OkHttpClient.Builder()
    .connectTimeout(Constants.CONNECTION_TIMEOUT, TimeUnit.SECONDS)
    .readTimeout(Constants.READ_TIMEOUT, TimeUnit.SECONDS)
    .writeTimeout(Constants.WRITE_TIMEOUT, TimeUnit.SECONDS)
    .build()

private val retrofit = Retrofit.Builder()
    .baseUrl(Constants.BASE_URL)
    .client(okHttpClient)
    .addConverterFactory(GsonConverterFactory.create())
    .build()

val sttService: STTService = retrofit.create(STTService::class.java)

class ConfirmActivity : AppCompatActivity() {

    private lateinit var readonlyTextView: TextView
    private lateinit var resultEditText: EditText
    private lateinit var confirmEditText: EditText
    private lateinit var playButton: Button
    private lateinit var nextButton: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var progressText: TextView // 추가된 변수
    private lateinit var aiButton: Button

    private var recordedFilePath: String? = null
    private var recordedFileName: String? = null
    private var mediaPlayer: MediaPlayer? = null
    private val networkService = NetworkService.getInstance()

    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_confirm)

        aiButton.setOnClickListener{
            val oriText = readonlyTextView.text.toString()
            val aiText = confirmEditText.text.toString()

            lifecycleScope.launch {
                try {

                    val response = withContext(Dispatchers.IO) {
                        sttService.recommendText(RecommendRequest(oriText, "", aiText))  // 서버 요청 수행
                    }

                    if (response.isSuccessful) {
                        val resultText = response.body()?.processed_content ?: ""
                        if (resultText.isNotEmpty()) {
                            resultEditText.setText(resultText)
                        } else {
                            showError("변환된 텍스트가 없습니다.")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        Log.e("STT_DEBUG", "Error body: $errorBody")
                        showError("서버 오류: ${response.code()}")
                    }
                } catch (e: Exception) {
                    Log.e("ConfirmActivity", "Upload error", e)
                    val errorMessage = when (e) {
                        is java.net.SocketTimeoutException -> "업로드 시간이 초과되었습니다. 파일 크기를 확인해주세요."
                        else -> "업로드에 실패했습니다: ${e.message}"
                    }
                    showError(errorMessage)
                } finally {
                    showLoading(false)
                    hideProgress()
                }
            }
        }

        initViews()
        setupData()
        setupListeners()

        // STT 요청 실행
        if (isValidFile()) {
            requestServerSTT()
        } else {
            showError("유효하지 않은 파일입니다.")
            // 디버깅을 위한 추가 정보
            Log.e("STT_DEBUG", "Invalid file - Path: $recordedFilePath")
            if (!recordedFilePath.isNullOrEmpty()) {
                val file = File(recordedFilePath!!)
                Log.e("STT_DEBUG", "File exists: ${file.exists()}")
                Log.e("STT_DEBUG", "File size: ${file.length()}")
            }
        }
    }

    private fun initViews() {
        readonlyTextView = findViewById(R.id.readonly_text_form)
        resultEditText = findViewById(R.id.result_edittext_form)
        confirmEditText = findViewById(R.id.confirm_edittext_form)
        playButton = findViewById(R.id.play_btn)
        nextButton = findViewById(R.id.next_btn)
        progressBar = findViewById(R.id.progress_bar)
        progressText = findViewById(R.id.progress_text)
        aiButton = findViewById(R.id.ai_button)
    }

    private fun setupData() {
        recordedFilePath = intent.getStringExtra("renamedFile")
        recordedFileName = recordedFilePath?.let { File(it).nameWithoutExtension } ?: "no_title"

        // 파일명을 UI에 표시
        val filenameTextView = findViewById<TextView>(R.id.filename_text)
        filenameTextView.text = recordedFileName
    }

    private fun setupListeners() {
        playButton.setOnClickListener { playAudio() }
        nextButton.setOnClickListener { uploadData() }  // 업로드 버튼 클릭 시 호출
    }

    private fun uploadData() {
        if (!isValidFile()) return

        val resultText = resultEditText.text.toString().trim()
        val processText = confirmEditText.text.toString().trim()

        if (resultText.isEmpty()) {
            showError("최종 내용을 입력해주세요.")
            return
        }

        showLoading(true)
        showProgress("데이터를 업로드 중입니다...")

        lifecycleScope.launch {
            try {
                val startTime = System.currentTimeMillis()

                val response = withContext(Dispatchers.IO) {
                    makeSTTRequest(resultText, processText)  // 서버 요청 수행
                }

                val endTime = System.currentTimeMillis()
                val duration = (endTime - startTime) / 1000.0
                Log.d("STT_DEBUG", "Upload completed in ${String.format("%.2f", duration)} seconds")

                handleUploadResponse(response)  // 성공/실패 처리

            } catch (e: Exception) {
                Log.e("ConfirmActivity", "Upload error", e)
                val errorMessage = when (e) {
                    is java.net.SocketTimeoutException -> "업로드 시간이 초과되었습니다. 파일 크기를 확인해주세요."
                    else -> "업로드에 실패했습니다: ${e.message}"
                }
                showError(errorMessage)
            } finally {
                showLoading(false)
                hideProgress()
            }
        }
    }


    private fun isValidFile(): Boolean {
        if (recordedFilePath.isNullOrEmpty()) return false

        val file = File(recordedFilePath!!)
        return file.exists() && file.length() > 0 && file.length() <= Constants.MAX_FILE_SIZE
    }

    private fun playAudio() {
        if (!isValidFile()) {
            showError("재생할 파일이 없습니다.")
            return
        }

        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    mediaPlayer?.release()
                    mediaPlayer = MediaPlayer().apply {
                        setDataSource(recordedFilePath)
                        setOnPreparedListener {
                            runOnUiThread {
                                start()
                                showSuccess("재생을 시작합니다.")
                            }
                        }
                        setOnCompletionListener {
                            runOnUiThread {
                                showSuccess("재생이 완료되었습니다.")
                            }
                        }
                        setOnErrorListener { _, what, extra ->
                            Log.e("MediaPlayer", "Error: what=$what, extra=$extra")
                            runOnUiThread {
                                showError("재생 중 오류가 발생했습니다.")
                            }
                            false
                        }
                        prepareAsync() // 비동기 준비
                    }
                }
            } catch (e: Exception) {
                Log.e("ConfirmActivity", "Audio play error", e)
                showError("오디오 재생에 실패했습니다.")
            }
        }
    }

    private fun requestServerSTT() {
        if (!isValidFile()) {
            showError("유효하지 않은 파일입니다.")
            return
        }

        val file = File(recordedFilePath!!)
        val requestFile = file.asRequestBody("audio/m4a".toMediaTypeOrNull())
        val filePart = MultipartBody.Part.createFormData("file", file.name, requestFile)

        showLoading(true)
        showProgress("음성을 텍스트로 변환 중입니다...")

        lifecycleScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    sttService.uploadAudio(filePart) // 새 API 함수 사용
                }

                if (response.isSuccessful) {
                    val resultText = response.body()?.result ?: ""
                    if (resultText.isNotEmpty()) {
                        readonlyTextView.text = resultText
                        showSuccess("음성 변환이 완료되었습니다.")

                        requestOnCreateRecommend(resultText)
                    } else {
                        showError("변환된 텍스트가 없습니다.")
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    Log.e("STT_DEBUG", "Error body: $errorBody")
                    showError("서버 오류: ${response.code()}")
                }
            } catch (e: Exception) {
                showError("요청 실패: ${e.message}")
                Log.e("ConfirmActivity", "STT 요청 실패", e)
            } finally {
                showLoading(false)
                hideProgress()
            }
        }
    }

    private fun requestOnCreateRecommend(text: String) {

        lifecycleScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    sttService.recommendText(RecommendRequest(text, "" , "")) // 새 API 함수 사용
                }

                if (response.isSuccessful) {
                    val resultText = response.body()?.processed_content ?: ""
                    if (resultText.isNotEmpty()) {
                        resultEditText.setText(resultText)
                        showSuccess("추천 내용이 생성되었습니다.")
                    } else {
                        showError("추천 내용을 생성하는데 실패 했습니다.")
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    Log.e("STT_DEBUG", "Error body: $errorBody")
                    showError("서버 오류: ${response.code()}")
                }
            } catch (e: Exception) {
                showError("요청 실패: ${e.message}")
                Log.e("ConfirmActivity", "STT 요청 실패", e)
            } finally {
                showLoading(false)
                hideProgress()
            }
        }
    }



    private suspend fun makeSTTRequest(text: String, processText: String): Response<STTResultResponse> {
        val file = File(recordedFilePath!!)

        // 파일 MIME 타입 자동 감지
        val mimeType = when (file.extension.lowercase()) {
            "m4a" -> "audio/m4a"
            "mp3" -> "audio/mp3"
            "wav" -> "audio/wav"
            "3gp" -> "audio/3gp"
            "aac" -> "audio/aac"
            else -> "audio/*"
        }

        Log.d("STT_DEBUG", "Detected MIME type: $mimeType")

        val requestFile = RequestBody.create(mimeType.toMediaTypeOrNull(), file)
        val filePart = MultipartBody.Part.createFormData("file", file.name, requestFile)

        val id = RequestBody.create("text/plain".toMediaTypeOrNull(), "3")
        val receiverId = RequestBody.create("text/plain".toMediaTypeOrNull(), "4")
        val textBody = RequestBody.create(Constants.MEDIA_TYPE_TEXT.toMediaTypeOrNull(), text)
        val title = RequestBody.create(Constants.MEDIA_TYPE_TEXT.toMediaTypeOrNull(), recordedFileName ?: "no_title")
        val processTextBody = RequestBody.create(Constants.MEDIA_TYPE_TEXT.toMediaTypeOrNull(), processText)

        Log.d("STT_DEBUG", "Request parameters:")
        Log.d("STT_DEBUG", "- id: ${Constants.DEFAULT_USER_ID}")
        Log.d("STT_DEBUG", "- recieverId: ${Constants.DEFAULT_RECEIVER_ID}")
        Log.d("STT_DEBUG", "- text: '$text'")
        Log.d("STT_DEBUG", "- title: '${recordedFileName ?: "no_title"}'")
        Log.d("STT_DEBUG", "- processText: '$processText'")

        return networkService.sttService.postAudio(filePart, id, receiverId, textBody, title, processTextBody)
    }

    private fun handleSTTResponse(response: Response<STTResponse>, isInitialRequest: Boolean) {
        Log.d("STT_DEBUG", "Response code: ${response.code()}")
        Log.d("STT_DEBUG", "Response message: ${response.message()}")

        if (response.isSuccessful) {
            val responseBody = response.body()
            Log.d("STT_DEBUG", "Response body: $responseBody")

            val resultText = responseBody?.text ?: ""
            Log.d("STT", "resultText: '$resultText'")

            if (isInitialRequest) {
                if (resultText.isNotEmpty()) {
                    readonlyTextView.text = resultText
                    resultEditText.setText(resultText)
                    showSuccess("음성 변환이 완료되었습니다.")
                } else {
                    readonlyTextView.text = "변환된 텍스트가 없습니다."
                    showError("음성을 인식할 수 없습니다. 다시 녹음해주세요.")
                }
            }
        } else {
            // 에러 응답 본문 로깅
            try {
                val errorBody = response.errorBody()?.string()
                Log.e("STT_DEBUG", "Error response body: $errorBody")
            } catch (e: Exception) {
                Log.e("STT_DEBUG", "Error reading error body: ${e.message}")
            }

            val errorMessage = when (response.code()) {
                400 -> "잘못된 요청입니다. 파일 형식을 확인해주세요."
                401 -> "인증에 실패했습니다."
                404 -> "서버를 찾을 수 없습니다."
                413 -> "파일 크기가 너무 큽니다."
                415 -> "지원하지 않는 파일 형식입니다."
                500 -> "서버 내부 오류가 발생했습니다."
                502 -> "서버가 응답하지 않습니다."
                503 -> "서비스를 사용할 수 없습니다."
                else -> "알 수 없는 오류가 발생했습니다. (${response.code()})"
            }
            showError(errorMessage)
        }
    }

    private fun handleUploadResponse(response: Response<STTResultResponse>) {
        if (response.isSuccessful) {
            showSuccess("업로드가 완료되었습니다.")
            startActivity(Intent(this@ConfirmActivity, MainActivity::class.java))
            finish()
        } else {
            val errorMessage = when (response.code()) {
                400 -> "업로드 데이터가 올바르지 않습니다."
                401 -> "권한이 없습니다."
                413 -> "파일 크기가 너무 큽니다."
                500 -> "서버 오류로 업로드에 실패했습니다."
                else -> "업로드에 실패했습니다. (${response.code()})"
            }
            showError(errorMessage)
        }
    }

    private fun showLoading(show: Boolean) {
        progressBar.visibility = if (show) View.VISIBLE else View.GONE
        nextButton.isEnabled = !show
        playButton.isEnabled = !show

        if (show) {
            nextButton.alpha = 0.5f
            playButton.alpha = 0.5f
        } else {
            nextButton.alpha = 1.0f
            playButton.alpha = 1.0f
        }
    }

    private fun showProgress(message: String) {
        progressText.text = message
        progressText.visibility = View.VISIBLE
    }

    private fun hideProgress() {
        progressText.visibility = View.GONE
    }

    private fun showError(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun showSuccess(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun onPause() {
        super.onPause()
        mediaPlayer?.pause()
    }

    override fun onStop() {
        super.onStop()
        mediaPlayer?.stop()
    }

    override fun onDestroy() {
        super.onDestroy()
        mediaPlayer?.release()
        mediaPlayer = null
    }
}