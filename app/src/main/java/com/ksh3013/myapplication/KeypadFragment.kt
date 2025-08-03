package com.ksh3013.myapplication

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.ksh3013.myapplication.R

class KeypadFragment : Fragment() {

    private lateinit var numstrTextView: TextView
    private var currentNumber = ""

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_keypad, container, false)

        numstrTextView = view.findViewById(R.id.numstr)

        // 백스페이스 버튼 추가
        val backspaceButton = view.findViewById<ImageButton>(R.id.backspace)
        backspaceButton.setOnClickListener {
            if (currentNumber.isNotEmpty()) {
                currentNumber = currentNumber.dropLast(1) // 마지막 문자 삭제
                numstrTextView.text = formatAsPhoneNumber(currentNumber)
            }
        }

        val call_btn = view.findViewById<Button>(R.id.call_btn)

        call_btn.setOnClickListener{
            val intent = Intent(this.context, RecordActivity::class.java)
            startActivity(intent)
        }


        // 숫자 버튼 ID 리스트
        val buttonIds = listOf(
            R.id.zero to "0",
            R.id.one to "1",
            R.id.two to "2",
            R.id.three to "3",
            R.id.four to "4",
            R.id.five to "5",
            R.id.six to "6",
            R.id.seven to "7",
            R.id.eight to "8",
            R.id.nine to "9"
        )

        // 각 버튼에 클릭 이벤트 설정
        for ((id, number) in buttonIds) {
            view.findViewById<Button>(id).setOnClickListener {
                appendNumber(number)
            }
        }

        return view
    }

    private fun appendNumber(digit: String) {
        // 최대 11자리까지만 입력 허용 (01012345678)
        if (currentNumber.length >= 11) return

        currentNumber += digit
        numstrTextView.text = formatAsPhoneNumber(currentNumber)
    }

    // 전화번호 형식으로 포맷팅 (예: 010-1234-5678)
    private fun formatAsPhoneNumber(number: String): String {
        return when (number.length) {
            in 0..3 -> number
            in 4..7 -> "${number.substring(0, 3)}-${number.substring(3)}"
            in 8..11 -> "${number.substring(0, 3)}-${number.substring(3, 7)}-${number.substring(7)}"
            else -> number
        }
    }
}
