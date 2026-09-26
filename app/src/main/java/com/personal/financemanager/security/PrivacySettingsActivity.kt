
package com.personal.financemanager.security

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.format.DateFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.fragment.app.FragmentActivity
import com.personal.financemanager.R
import java.util.Date
import java.util.concurrent.Executors

class PrivacySettingsActivity : FragmentActivity() {
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var preferences: PrivacyPreferences
    private lateinit var diagnosticsText: TextView
    private var building = false

    private val enableLock = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        preferences.appLockEnabled = result.resultCode == RESULT_OK
        if (preferences.appLockEnabled) AppSecurityCoordinator.markAuthenticated() else AppSecurityCoordinator.resetAuthentication()
        rebuild()
    }

    // Turning the lock off is a security downgrade: confirm identity first, even when the
    // settings screen is already open (e.g. left in the foreground on an unlocked phone).
    private val disableLock = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            preferences.appLockEnabled = false
            AppSecurityCoordinator.resetAuthentication()
        }
        rebuild()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = PrivacyPreferences.get(this)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        rebuild()
    }

    override fun onResume() {
        super.onResume()
        applyScreenshotPolicy()
        SyncDiagnosticsStore.get(this).refreshWorkManagerState()
        if (::diagnosticsText.isInitialized) diagnosticsText.postDelayed({ refreshDiagnostics() }, 250)
    }

    override fun onDestroy() { executor.shutdown(); super.onDestroy() }

    private fun rebuild() {
        building = true
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(28))
        }
        root.addView(title(if (intent.getBooleanExtra(EXTRA_ONBOARDING, false)) "کنترل حریم خصوصی" else "امنیت و حریم خصوصی", 26f))
        root.addView(body("این تنظیمات روی تمام صفحه‌ها، ورود پیامک و همگام‌سازی اعمال می‌شوند. متن خام پیامک به‌صورت پیش‌فرض به سرور ارسال نمی‌شود."))

        root.addView(section("ورود و نمایش"))
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val authAvailable = BiometricManager.from(this).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
        root.addView(toggle("قفل برنامه", "بازکردن برنامه با بیومتریک یا قفل دستگاه", preferences.appLockEnabled, authAvailable) { checked ->
            if (checked) {
                enableLock.launch(Intent(this, PrivacyGateActivity::class.java).putExtra(PrivacyGateActivity.EXTRA_ENABLING, true))
            } else {
                disableLock.launch(Intent(this, PrivacyGateActivity::class.java).putExtra(PrivacyGateActivity.EXTRA_ENABLING, true))
            }
        })
        root.addView(toggle("جلوگیری از اسکرین‌شات", "اعمال FLAG_SECURE روی تمام Activityها", preferences.blockScreenshots, true) { checked ->
            preferences.blockScreenshots = checked
            applyScreenshotPolicy()
        })
        root.addView(toggle("مخفی‌کردن مبلغ‌ها", "حالت پیش‌فرض مبلغ‌ها در داشبورد و گزارش‌ها", preferences.hideAmounts, true) { checked ->
            preferences.hideAmounts = checked
        })

        root.addView(section("متن خام پیامک"))
        root.addView(toggle("ذخیره محلی متن خام", "برای بررسی Parser؛ با خاموش‌کردن، متن‌های قبلی نیز پاک می‌شوند", preferences.storeRawSmsLocally, true) { checked ->
            if (!checked) confirmDisableRawSms() else preferences.storeRawSmsLocally = true
        })
        root.addView(toggle("ارسال نسخه پاک‌سازی‌شده در Sync", "پیش‌فرض خاموش؛ شماره‌ها، مبلغ‌ها و کدها قبل از ارسال ماسک می‌شوند", preferences.syncSanitizedRawSms, preferences.storeRawSmsLocally) { checked ->
            preferences.syncSanitizedRawSms = checked
        })
        root.addView(retentionPicker())
        root.addView(Button(this).apply {
            text = "پاک‌سازی فوری تمام متن‌های خام"
            setOnClickListener { confirmPurge() }
        }, matchParams(top = 10))

        root.addView(section("وضعیت همگام‌سازی"))
        diagnosticsText = body("")
        root.addView(diagnosticsText)
        root.addView(Button(this).apply {
            text = "به‌روزرسانی وضعیت Sync"
            setOnClickListener {
                SyncDiagnosticsStore.get(this@PrivacySettingsActivity).refreshWorkManagerState()
                postDelayed({ refreshDiagnostics() }, 300)
            }
        }, matchParams(top = 8))
        root.addView(body("سیاست تعارض: ویرایش محلی که بعد از شروع ارسال تغییر کرده، Pending باقی می‌ماند و در نوبت بعدی دوباره ارسال می‌شود؛ داده محلی بی‌صدا از دست نمی‌رود."))

        root.addView(Button(this).apply {
            text = getString(
                if (intent.getBooleanExtra(EXTRA_ONBOARDING, false)) {
                    R.string.privacy_continue
                } else {
                    R.string.close
                }
            )
            setOnClickListener { finish() }
        }, matchParams(top = 20))

        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
        building = false
        refreshDiagnostics()
        applyScreenshotPolicy()
    }

    private fun retentionPicker(): View {
        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(10), 0, 0) }
        container.addView(title("مدت نگهداری متن خام", 16f))
        val labels = listOf("اصلاً نگهداری نشود", "۷ روز", "۳۰ روز", "۹۰ روز", "تا پاک‌سازی دستی")
        val values = listOf(0, 7, 30, 90, -1)
        val spinner = Spinner(this)
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
        spinner.setSelection(values.indexOf(preferences.rawSmsRetentionDays).takeIf { it >= 0 } ?: 2)
        spinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (building) return
                preferences.rawSmsRetentionDays = values[position]
                runCleanup(values[position])
            }
        }
        container.addView(spinner, LinearLayout.LayoutParams(-1, dp(52)))
        return container
    }

    private fun confirmDisableRawSms() {
        AlertDialog.Builder(this)
            .setTitle("توقف ذخیره متن خام؟")
            .setMessage("متن‌های خام موجود پاک می‌شوند. اطلاعات استخراج‌شده تراکنش‌ها باقی می‌مانند.")
            .setPositiveButton("توقف و پاک‌سازی") { _, _ ->
                preferences.storeRawSmsLocally = false
                runCleanup(0)
                rebuild()
            }
            .setNegativeButton("انصراف") { _, _ -> rebuild() }
            .show()
    }

    private fun confirmPurge() {
        AlertDialog.Builder(this)
            .setTitle("پاک‌سازی متن خام")
            .setMessage("این عملیات قابل بازگردانی نیست؛ تراکنش‌های استخراج‌شده حذف نمی‌شوند.")
            .setPositiveButton("پاک‌سازی") { _, _ -> runCleanup(0) }
            .setNegativeButton("انصراف", null)
            .show()
    }

    private fun runCleanup(days: Int) {
        executor.execute {
            val result = if (days == 0) RawSmsDatabaseCleaner.purgeAll(applicationContext)
            else RawSmsDatabaseCleaner.applyRetention(applicationContext, days)
            runOnUiThread {
                Toast.makeText(this, "${result.clearedRows} رکورد پاک‌سازی شد", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun refreshDiagnostics() {
        val snapshot = SyncDiagnosticsStore.get(this).snapshot()
        val state = when (snapshot.state) {
            "RUNNING" -> "در حال اجرا"
            "SUCCEEDED" -> "موفق"
            "RETRY" -> "در انتظار تلاش مجدد"
            "FAILED" -> "ناموفق"
            else -> "هنوز اجرا نشده"
        }
        val last = if (snapshot.finishedAt > 0) DateFormat.getDateFormat(this).format(Date(snapshot.finishedAt)) + " " + DateFormat.getTimeFormat(this).format(Date(snapshot.finishedAt)) else "—"
        diagnosticsText.text = buildString {
            append("آخرین وضعیت: $state\n")
            append("آخرین پایان: $last\n")
            append("مدت اجرا: ${snapshot.durationMillis / 1000} ثانیه\n")
            append("در صف: ${snapshot.queuedCount} | در حال اجرا: ${snapshot.runningCount} | ناموفق: ${snapshot.failedCount}\n")
            append("تلاش مجدد: ${snapshot.retryCount} | تعارض محافظت‌شده: ${snapshot.conflictCount}")
            if (snapshot.lastDetail.isNotBlank()) append("\nجزئیات: ${snapshot.lastDetail}")
        }
    }

    private fun toggle(title: String, subtitle: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
            val text = LinearLayout(this@PrivacySettingsActivity).apply {
                orientation = LinearLayout.VERTICAL
                addView(title(title, 16f))
                addView(body(subtitle))
            }
            addView(text, LinearLayout.LayoutParams(0, -2, 1f))
            addView(Switch(this@PrivacySettingsActivity).apply {
                isChecked = checked
                isEnabled = enabled
                setOnCheckedChangeListener { _, value -> if (!building) onChange(value) }
            })
        }

    private fun section(value: String): TextView = title(value, 20f).apply { setPadding(0, dp(22), 0, dp(6)) }
    private fun title(value: String, size: Float): TextView = TextView(this).apply {
        text = value; textSize = size; setTextColor(textColor()); gravity = Gravity.START
    }
    private fun body(value: String): TextView = TextView(this).apply {
        text = value; textSize = 14f; setTextColor(secondaryTextColor()); gravity = Gravity.START; setLineSpacing(0f, 1.2f)
    }
    private fun matchParams(top: Int = 0) = LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(top) }
    private fun applyScreenshotPolicy() {
        if (preferences.blockScreenshots) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    private fun textColor(): Int = if (isNight()) Color.WHITE else Color.rgb(28, 28, 30)
    private fun secondaryTextColor(): Int = if (isNight()) Color.LTGRAY else Color.DKGRAY
    private fun isNight(): Boolean = (resources.configuration.uiMode and 0x30) == 0x20
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object { const val EXTRA_ONBOARDING = "privacy_onboarding" }
}
