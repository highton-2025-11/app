package com.ksh3013.myapplication

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.ksh3013.myapplication.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {
    private val binding: ActivityMainBinding by lazy {
        ActivityMainBinding.inflate(layoutInflater)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        window.statusBarColor = ContextCompat.getColor(this, R.color.white)
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setBottomNavView()
        if (savedInstanceState == null) {
            binding.bottomNav.selectedItemId = R.id.keypad
        }
    }

    private fun setBottomNavView() {
        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.keypad -> {
                    supportFragmentManager.beginTransaction().replace(R.id.main_cont, KeypadFragment()).commit()
                    true
                }
                R.id.recent -> {
                    supportFragmentManager.beginTransaction().replace(R.id.main_cont, RecentFragment()).commit()
                    true
                }
                R.id.list -> {
                    supportFragmentManager.beginTransaction().replace(R.id.main_cont, ListFragment()).commit()
                    true
                }
                else -> false
            }
        }
    }
}