package com.apexlink.racing

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.MotionEvent
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign

class MainActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var rotSensor: Sensor? = null

    private lateinit var ipInput: EditText
    private lateinit var profileSpinner: Spinner
    private lateinit var statusText: TextView
    private lateinit var steerAngleText: TextView
    private lateinit var connectBtn: Button

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var zeroRollRad = 0f
    private var lastRollRad = 0f

    @Volatile private var steerNorm = 0f
    @Volatile private var throttleVal = 0f
    @Volatile private var brakeVal = 0f
    @Volatile private var handbrakeVal = false
    @Volatile private var gearUpVal = false
    @Volatile private var gearDownVal = false

    private val profiles = listOf(
        Triple("Forza (85°)", 85f, 1.15f),
        Triple("NFS (70°)", 70f, 1.0f),
        Triple("Ride 5 (58°)", 58f, 1.28f),
        Triple("TT Isle of Man 3 (50°)", 50f, 1.35f),
        Triple("MotoGP (62°)", 62f, 1.22f)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        ipInput = findViewById(R.id.ipInput)
        profileSpinner = findViewById(R.id.profileSpinner)
        statusText = findViewById(R.id.statusText)
        steerAngleText = findViewById(R.id.steerAngleText)
        connectBtn = findViewById(R.id.connectBtn)

        profileSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            profiles.map { it.first }
        )

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        rotSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)

        findViewById<Button>(R.id.centerBtn).setOnClickListener {
            zeroRollRad = lastRollRad
        }

        connectBtn.setOnClickListener {
            if (webSocket == null) {
                connectToPc()
            } else {
                webSocket?.close(1000, "User disconnect")
                webSocket = null
                connectBtn.text = "Connect"
                statusText.text = "Disconnected"
            }
        }

        bindHold(findViewById(R.id.throttleBtn)) { pressed ->
            throttleVal = if (pressed) 1.0f else 0.0f
            sendState()
        }
        bindHold(findViewById(R.id.brakeBtn)) { pressed ->
            brakeVal = if (pressed) 1.0f else 0.0f
            sendState()
        }
        bindHold(findViewById(R.id.auxBtn)) { pressed ->
            handbrakeVal = pressed
            sendState()
        }
        bindHold(findViewById(R.id.gearUpBtn)) { pressed ->
            gearUpVal = pressed
            sendState()
        }
        bindHold(findViewById(R.id.gearDownBtn)) { pressed ->
            gearDownVal = pressed
            sendState()
        }
    }

    private fun bindHold(button: Button, onChange: (Boolean) -> Unit) {
        button.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    onChange(true)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    onChange(false)
                }
            }
            true
        }
    }

    private fun connectToPc() {
        val ip = ipInput.text.toString().trim()
        val url = "ws://$ip:8765/ws"
        statusText.text = "Connecting to $ip..."
        val req = Request.Builder().url(url).build()
        webSocket = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                runOnUiThread {
                    statusText.text = "Connected ($ip)"
                    connectBtn.text = "Disconnect"
                }
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                runOnUiThread {
                    statusText.text = "Connection error: ${t.message}"
                    connectBtn.text = "Connect"
                    webSocket = null
                }
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                runOnUiThread {
                    statusText.text = "Disconnected"
                    connectBtn.text = "Connect"
                    webSocket = null
                }
            }
        })
    }

    override fun onResume() {
        super.onResume()
        rotSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_GAME_ROTATION_VECTOR) return
        val rotMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
        SensorManager.getOrientation(rotMatrix, orientation)

        // orientation[1] = pitch in landscape steering axis
        lastRollRad = orientation[1]
        val deg = Math.toDegrees((lastRollRad - zeroRollRad).toDouble()).toFloat()

        val (_, maxDeg, linearity) = profiles[profileSpinner.selectedItemPosition]
        val clamped = max(-maxDeg, min(maxDeg, deg))
        val norm = clamped / maxDeg
        val deadzone = 0.025f
        steerNorm = if (abs(norm) <= deadzone) {
            0f
        } else {
            val rescaled = (abs(norm) - deadzone) / (1f - deadzone)
            sign(norm) * rescaled.pow(linearity)
        }

        steerAngleText.text = String.format("%.1f°", clamped)
        sendState()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun sendState() {
        val ws = webSocket ?: return
        val json = JSONObject().apply {
            put("type", "input")
            put("steer", steerNorm.toDouble())
            put("throttle", throttleVal.toDouble())
            put("brake", brakeVal.toDouble())
            put("handbrake", handbrakeVal)
            put("gearUp", gearUpVal)
            put("gearDown", gearDownVal)
        }
        ws.send(json.toString())
    }
}
