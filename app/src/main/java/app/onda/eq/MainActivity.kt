package app.onda.eq

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider

class MainActivity : AppCompatActivity() {

    private lateinit var bars: EqBarsView
    private lateinit var powerSwitch: MaterialSwitch
    private lateinit var statusText: TextView
    private lateinit var chips: ChipGroup
    private lateinit var bassSlider: Slider
    private lateinit var limiterSwitch: MaterialSwitch
    private lateinit var keepGlobalSwitch: MaterialSwitch
    private lateinit var info: TextView
    private var binding = false

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        EqEngine.init(this)

        bars = findViewById(R.id.bars)
        powerSwitch = findViewById(R.id.powerSwitch)
        statusText = findViewById(R.id.statusText)
        chips = findViewById(R.id.chips)
        bassSlider = findViewById(R.id.bassSlider)
        limiterSwitch = findViewById(R.id.limiterSwitch)
        keepGlobalSwitch = findViewById(R.id.keepGlobalSwitch)
        info = findViewById(R.id.info)

        for (p in Preset.ALL) {
            val chip = layoutInflater.inflate(R.layout.item_chip, chips, false) as Chip
            chip.id = View.generateViewId()
            chip.text = p.name
            chip.tag = p
            chips.addView(chip)
        }
        chips.setOnCheckedStateChangeListener { group, ids ->
            if (binding) return@setOnCheckedStateChangeListener
            val chip = ids.firstOrNull()?.let { group.findViewById<Chip>(it) }
            (chip?.tag as? Preset)?.let { applyPreset(it) }
        }

        bars.onGainChanged = { band, g ->
            EqEngine.update { gains[band] = g }
            clearPresetSelection()
        }

        powerSwitch.setOnCheckedChangeListener { _, on ->
            if (binding) return@setOnCheckedChangeListener
            EqEngine.update { enabled = on }
            if (on) {
                requestNotificationPermission()
                EqService.start(this)
                EqEngine.ensureGlobal()
            } else {
                EqService.stop(this)
            }
            refreshUi()
        }

        bassSlider.addOnChangeListener { _, value, fromUser ->
            if (fromUser) {
                EqEngine.update { bass = value / 100f }
                clearPresetSelection()
            }
        }

        limiterSwitch.setOnCheckedChangeListener { _, on ->
            if (!binding) EqEngine.update { limiter = on }
        }

        keepGlobalSwitch.setOnCheckedChangeListener { _, on ->
            if (binding) return@setOnCheckedChangeListener
            EqEngine.update { keepGlobal = on }
            if (on) EqEngine.ensureGlobal() else EqEngine.releaseGlobal()
            info.text = EqEngine.statusText()
        }

        findViewById<Button>(R.id.resetButton).setOnClickListener { applyPreset(Preset.FLAT) }

        if (EqEngine.state.enabled) {
            EqService.start(this)
            EqEngine.ensureGlobal()
        }
        refreshUi()
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun applyPreset(p: Preset) {
        EqEngine.update {
            gains = p.gains.copyOf()
            bass = p.bass
        }
        refreshUi()
    }

    private fun clearPresetSelection() {
        binding = true
        chips.clearCheck()
        binding = false
    }

    private fun refreshUi() {
        binding = true
        val s = EqEngine.state
        powerSwitch.isChecked = s.enabled
        statusText.setText(if (s.enabled) R.string.status_on else R.string.status_off)
        bars.setAll(s.gains)
        bars.alpha = if (s.enabled) 1f else 0.45f
        bassSlider.value = (Math.round(s.bass * 20f) * 5f).coerceIn(0f, 100f)
        limiterSwitch.isChecked = s.limiter
        keepGlobalSwitch.isChecked = s.keepGlobal
        info.text = EqEngine.statusText()

        chips.clearCheck()
        val match = Preset.ALL.firstOrNull { it.matches(s) }
        if (match != null) {
            for (i in 0 until chips.childCount) {
                val c = chips.getChildAt(i) as Chip
                if (c.tag === match) chips.check(c.id)
            }
        }
        binding = false
    }
}
