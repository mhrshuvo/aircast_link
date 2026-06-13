package studio.aircast.link.ui.transform

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.content.res.ColorStateList
import android.media.AudioFormat
import android.os.Build
import android.os.Bundle
import android.util.Size
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import android.media.MediaFormat
import io.github.thibaultbee.streampack.core.elements.encoders.AudioCodecConfig
import io.github.thibaultbee.streampack.core.elements.encoders.VideoCodecConfig
import io.github.thibaultbee.streampack.core.streamers.single.SingleStreamer
import io.github.thibaultbee.streampack.core.streamers.single.cameraSingleStreamer
import io.github.thibaultbee.streampack.core.configuration.mediadescriptor.UriMediaDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import studio.aircast.link.databinding.FragmentTransformBinding
import java.net.HttpURLConnection
import java.net.URL

class TransformFragment : Fragment() {

    private var _binding: FragmentTransformBinding? = null
    private val binding get() = _binding!!

    private var streamer: SingleStreamer? = null
    private var isStreaming = false

    private var targetIp: String? = null
    private var targetPort: Int? = null
    private var targetLabel: String? = null

    private val qrScannerLauncher = registerForActivityResult(ScanContract()) { result ->
        if (result.contents != null) {
            try {
                val payload = JSONObject(result.contents)
                val ip = payload.getString("ip")
                val port = payload.getInt("port")
                val label = payload.getString("label")

                targetIp = ip
                targetPort = port
                targetLabel = label

                binding.txtTargetAddress.text = "Target: srt://$ip:$port"
                binding.btnStreamAction.isEnabled = true
                binding.btnStreamAction.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#10B981"))
                binding.txtConnectionMessage.text = "Ready to broadcast to desktop app"
                
                binding.txtStatusBadge.text = "READY"
                binding.cardStatusBadge.setCardBackgroundColor(Color.parseColor("#3B82F6")) // Blue for ready

            } catch (e: Exception) {
                Toast.makeText(context, "Invalid QR code format", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val cameraGranted = permissions[Manifest.permission.CAMERA] ?: false
        val audioGranted = permissions[Manifest.permission.RECORD_AUDIO] ?: false
        if (cameraGranted && audioGranted) {
            initStreamer()
        } else {
            Toast.makeText(context, "Camera and Audio permissions are required to stream", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTransformBinding.inflate(inflater, container, false)
        val root: View = binding.root

        binding.btnScanQr.setOnClickListener {
            val options = ScanOptions()
            options.setPrompt("Scan the QR code displayed on AirCast Studio")
            options.setBeepEnabled(true)
            options.setOrientationLocked(false)
            qrScannerLauncher.launch(options)
        }

        binding.btnStreamAction.setOnClickListener {
            toggleStreaming()
        }

        if (hasPermissions()) {
            initStreamer()
        } else {
            requestPermissions()
        }

        return root
    }

    private fun hasPermissions(): Boolean {
        return ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED && ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestPermissions() {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.CAMERA,
                Manifest.permission.RECORD_AUDIO
            )
        )
    }

    private fun initStreamer() {
        lifecycleScope.launch {
            try {
                val s = cameraSingleStreamer(context = requireContext())
                streamer = s
                binding.previewView.setVideoSourceProvider(s)

                val audioConfig = AudioCodecConfig(
                    mimeType = MediaFormat.MIMETYPE_AUDIO_AAC,
                    startBitrate = 128000,
                    sampleRate = 44100,
                    channelConfig = AudioFormat.CHANNEL_IN_STEREO
                )

                val videoConfig = VideoCodecConfig(
                    mimeType = MediaFormat.MIMETYPE_VIDEO_AVC,
                    startBitrate = 2000000,
                    resolution = Size(1280, 720),
                    fps = 30
                )

                s.setAudioConfig(audioConfig)
                s.setVideoConfig(videoConfig)
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Error initializing streamer: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun toggleStreaming() {
        val currentStreamer = streamer ?: return
        val ip = targetIp ?: return
        val port = targetPort ?: return

        if (isStreaming) {
            lifecycleScope.launch {
                try {
                    currentStreamer.stopStream()
                    currentStreamer.close()
                    isStreaming = false
                    withContext(Dispatchers.Main) {
                        updateUiState()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Error stopping stream: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        } else {
            lifecycleScope.launch {
                try {
                    val srtUrl = "srt://$ip:$port"
                    currentStreamer.open(UriMediaDescriptor(srtUrl))
                    currentStreamer.startStream()
                    isStreaming = true

                    withContext(Dispatchers.Main) {
                        updateUiState()
                    }

                    sendConnectedNotification(ip, port)

                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Error starting stream: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun updateUiState() {
        if (isStreaming) {
            binding.txtStatusBadge.text = "STREAMING"
            binding.cardStatusBadge.setCardBackgroundColor(Color.parseColor("#EF4444")) // Red for active streaming
            binding.btnStreamAction.text = "Stop Broadcast"
            binding.btnStreamAction.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#EF4444"))
            binding.btnScanQr.isEnabled = false
        } else {
            binding.txtStatusBadge.text = "READY"
            binding.cardStatusBadge.setCardBackgroundColor(Color.parseColor("#3B82F6")) // Blue for ready
            binding.btnStreamAction.text = "Start Broadcast"
            binding.btnStreamAction.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#10B981"))
            binding.btnScanQr.isEnabled = true
        }
    }

    private fun sendConnectedNotification(ip: String, port: Int) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val url = URL("http://$ip:7788/connected")
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")

                val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}"
                val jsonBody = JSONObject().apply {
                    put("port", port)
                    put("deviceName", deviceName)
                }.toString()

                connection.outputStream.use { os ->
                    val input = jsonBody.toByteArray(charset("utf-8"))
                    os.write(input, 0, input.size)
                }

                val responseCode = connection.responseCode
                if (responseCode == HttpURLConnection.HTTP_OK) {
                    withContext(Dispatchers.Main) {
                        binding.txtConnectionMessage.text = "Streaming to desktop app successfully"
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Pairing server rejected registration", Toast.LENGTH_SHORT).show()
                    }
                }
                connection.disconnect()
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Could not register connection: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        lifecycleScope.launch {
            try {
                streamer?.stopStream()
            } catch (e: Exception) {}
            try {
                streamer?.close()
            } catch (e: Exception) {}
            try {
                streamer?.release()
            } catch (e: Exception) {}
            streamer = null
        }
        _binding = null
    }
}