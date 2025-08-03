package com.ksh3013.myapplication

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

object GlobalRecent {
    var currentRecent: List<RecentResponse> = emptyList()
}

interface ListService {
    @GET("/audio/owner/{id}")
    suspend fun getRecent(
        @Path("id") id: Int
    ): Response<List<RecentResponse>>
}


data class RecentResponse (
    val id: Int,
    val title: String,
    val owner: UserEntity,
    val reciever: UserEntity,
    val audio: String,
    val text: String,
    val processText: String,
    val createdAt: String
)

data class UserEntity (
    val id: Int,
    val username: String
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

val recentService: ListService = retrofit.create(ListService::class.java)

class RecentFragment : Fragment() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: MessageAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        fetchRecentList()
    }

    private fun fetchRecentList() {
        val userInfo = UserInfo.currentUser ?: return

        lifecycleScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    recentService.getRecent(userInfo.id)
                }

                if (response.isSuccessful) {
                    val body = response.body() ?: emptyList()
                    GlobalRecent.currentRecent = body
                } else {
                    Log.e("RecentFragment", "서버 오류: ${response.code()}")
                }
            } catch (e: Exception) {
                Log.e("RecentFragment", "요청 실패", e)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_recent, container, false)

        recyclerView = view.findViewById(R.id.messageRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(requireContext())

        // 초기에는 빈 리스트로 설정
        adapter = MessageAdapter(
            GlobalRecent.currentRecent.map {
                MessageItem(it.id, it.title, it.reciever.username)
            },
            onItemClick = { item ->
                // 아이템 클릭 시 ID 넘기기
                val intent = Intent(requireContext(), BlessActivity::class.java).apply {
                    putExtra("itemId", item.id)
                }
                startActivity(intent)
            },
        )


        recyclerView.adapter = adapter

        return view
    }
}
