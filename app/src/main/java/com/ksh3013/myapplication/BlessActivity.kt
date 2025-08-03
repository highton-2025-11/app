package com.ksh3013.myapplication

import android.os.Bundle
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.w3c.dom.Text

class BlessActivity : AppCompatActivity() {

    val title_1 = findViewById<TextView>(R.id.title_1)
    val title_2 = findViewById<TextView>(R.id.filename_text)
    val name = findViewById<TextView>(R.id.readonly_text_form)
    val text = findViewById<TextView>(R.id.result_edittext_form)
    val pt = findViewById<TextView>(R.id.confirm_edittext_form)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_bless)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        val itemId = intent.getIntExtra("itemId", 0)

        val recent =  GlobalRecent.currentRecent.find { it.id == itemId }

        title_1.text = recent?.title ?: "제목없음"
        title_2.text = recent?.title ?: "제목없음"
        name.text = recent?.title ?: "제목없음"
        text.text = recent?.text ?: "본문없음"
        pt.text = recent?.processText ?: "본문없음"

    }
}