package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CameraEntity
import com.example.data.model.CameraPresets
import com.example.data.model.CameraProtocol

@Composable
fun AddEditCameraDialog(
  initialCamera: CameraEntity? = null,
  onDismiss: () -> Unit,
  onSave: (
    existingId: Long,
    name: String,
    streamUrl: String,
    protocol: CameraProtocol,
    username: String,
    password: String,
    auxiliaryCgiUrl: String,
  ) -> Unit,
) {
  var name by remember { mutableStateOf(initialCamera?.name ?: "Garage Wi-Fi Cam") }
  var streamUrl by remember {
    mutableStateOf(initialCamera?.streamUrl ?: "http://192.168.4.1:81/stream")
  }
  var protocol by remember {
    mutableStateOf(
      initialCamera?.let { CameraProtocol.fromName(it.protocol) } ?: CameraProtocol.AUTO,
    )
  }
  var username by remember { mutableStateOf(initialCamera?.username ?: "") }
  var password by remember { mutableStateOf(initialCamera?.password ?: "") }
  var auxiliaryCgiUrl by remember { mutableStateOf(initialCamera?.auxiliaryCgiUrl ?: "") }
  var urlError by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (initialCamera == null) {
          stringResource(R.string.add_camera_title)
        } else {
          stringResource(R.string.edit_camera_title)
        },
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (initialCamera == null) {
          Text(
            text = stringResource(R.string.preset_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            CameraPresets.all.forEach { preset ->
              FilterChip(
                selected = streamUrl == preset.defaultUrl,
                onClick = {
                  name = preset.label
                  streamUrl = preset.defaultUrl
                  protocol = preset.protocol
                  urlError = null
                },
                label = { Text(preset.label) },
              )
            }
          }
        }

        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text(stringResource(R.string.field_camera_name)) },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("camera_name_input"),
        )

        OutlinedTextField(
          value = streamUrl,
          onValueChange = {
            streamUrl = it
            urlError = null
          },
          label = { Text(stringResource(R.string.field_stream_url)) },
          placeholder = { Text("http://192.168.4.1:81/stream") },
          isError = urlError != null,
          supportingText = urlError?.let { err -> { Text(err) } },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("camera_url_input"),
        )

        Text(
          text = stringResource(R.string.field_protocol),
          style = MaterialTheme.typography.labelLarge,
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          CameraProtocol.entries.forEach { item ->
            FilterChip(
              selected = protocol == item,
              onClick = { protocol = item },
              label = { Text(item.displayName) },
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            label = { Text(stringResource(R.string.field_username)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(stringResource(R.string.field_password)) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }

        OutlinedTextField(
          value = auxiliaryCgiUrl,
          onValueChange = { auxiliaryCgiUrl = it },
          label = { Text(stringResource(R.string.field_cgi_url)) },
          placeholder = { Text("http://192.168.4.1/control?var=led_intensity&val=128") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val trimmedUrl = streamUrl.trim()
          if (!trimmedUrl.startsWith("http://", true) &&
            !trimmedUrl.startsWith("https://", true) &&
            !trimmedUrl.startsWith("rtsp://", true) &&
            !trimmedUrl.startsWith("rtsps://", true)
          ) {
            urlError = "Enter a valid http:// or rtsp:// URL"
            return@Button
          }
          onSave(
            initialCamera?.id ?: 0L,
            name.ifBlank { "Wi-Fi Camera" },
            trimmedUrl,
            protocol,
            username,
            password,
            auxiliaryCgiUrl,
          )
        },
        modifier = Modifier.testTag("save_camera_button"),
      ) {
        Text(stringResource(R.string.save_camera))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.cancel))
      }
    },
  )
}
