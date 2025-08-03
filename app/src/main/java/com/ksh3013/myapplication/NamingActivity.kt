package com.ksh3013.myapplication

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.File

class NamingActivity : AppCompatActivity() {

    private lateinit var namingEditText: EditText
    private lateinit var nextButton: Button
    private var recordedFilePath: String? = null  // 전달받은 원본 파일 경로

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_naming)

        namingEditText = findViewById(R.id.naming_edittext_form)
        nextButton = findViewById(R.id.next_btn)

        recordedFilePath = intent.getStringExtra("recordedFile")

        if (recordedFilePath == null) {
            Toast.makeText(this, "녹음 파일 경로를 불러오지 못했습니다.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        nextButton.setOnClickListener {
            val name = namingEditText.text.toString().trim()
            if (name.isEmpty()) {
                Toast.makeText(this, "이름을 입력해주세요.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            renameAndMoveFile(name)
        }
    }

    private fun renameAndMoveFile(newName: String) {
        val originalFile = File(recordedFilePath!!)
        val extension = originalFile.extension
        val newFile = File(originalFile.parent, "$newName.$extension")

        val renamed = originalFile.renameTo(newFile)

        if (renamed) {
            val intent = Intent(this, ConfirmActivity::class.java) // 다음 액티비티
            intent.putExtra("renamedFile", newFile.absolutePath)
            startActivity(intent)
            finish()
        } else {
            Toast.makeText(this, "파일 이름 변경에 실패했습니다.", Toast.LENGTH_SHORT).show()
        }
    }
}
