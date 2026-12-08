package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.models.User
import com.example.ui.components.VetoAvatar
import com.example.ui.theme.*
import com.example.ui.viewmodel.ProfilePhotoUiState

@Composable
fun ProfilePhotoDialog(
    user: User,
    state: ProfilePhotoUiState,
    onImageSelected: (Uri?) -> Unit,
    onSaveClick: () -> Unit,
    onRemoveClick: () -> Unit,
    onCancelClick: () -> Unit
) {
    val isBusy = state.isUploading || state.isRemoving || state.isProcessingSelection

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        onImageSelected(uri)
    }

    Dialog(
        onDismissRequest = { onCancelClick() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .testTag("profile_photo_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = VetoCardBackground,
            tonalElevation = 4.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, VetoCardBorder)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = stringResource(id = R.string.profile_photo_dialog_title),
                    style = VetoTypography.screenTitle,
                    color = VetoTextHeading,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = stringResource(id = R.string.profile_photo_dialog_subtitle),
                    style = VetoTypography.secondaryDescription,
                    color = VetoTextSecondary,
                    textAlign = TextAlign.Center
                )

                // Avatar / Selected Preview Circle
                Box(
                    modifier = Modifier
                        .size(132.dp)
                        .clip(CircleShape)
                        .border(2.dp, VetoPrimary.copy(alpha = 0.35f), CircleShape)
                        .background(VetoIceTeal),
                    contentAlignment = Alignment.Center
                ) {
                    val preview = state.previewBitmap
                    if (preview != null) {
                        Image(
                            bitmap = preview.asImageBitmap(),
                            contentDescription = stringResource(id = R.string.profile_photo_preview_label),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .testTag("profile_photo_preview_image")
                        )
                    } else {
                        VetoAvatar(
                            initials = user.avatarInitials,
                            name = user.name,
                            avatarUrl = user.avatarUrl,
                            size = 132,
                            backgroundColor = VetoIceTeal,
                            textColor = VetoPrimary,
                            isVerified = false
                        )
                    }

                    if (isBusy) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(34.dp),
                                strokeWidth = 3.dp
                            )
                        }
                    }
                }

                if (state.previewBitmap != null && !state.isUploading && !state.isRemoving) {
                    Surface(
                        color = VetoIceTeal,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.profile_photo_preview_label),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = VetoPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // Processing / Upload / Remove Progress
                if (state.isProcessingSelection) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp)),
                        color = VetoPrimary
                    )
                    Text(
                        text = stringResource(id = R.string.profile_photo_processing),
                        style = MaterialTheme.typography.labelMedium,
                        color = VetoTextSecondary
                    )
                } else if (state.isUploading) {
                    LinearProgressIndicator(
                        progress = { state.uploadProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp)),
                        color = VetoPrimary
                    )
                    Text(
                        text = stringResource(
                            id = R.string.profile_photo_uploading,
                            (state.uploadProgress.coerceIn(0f, 1f) * 100).toInt()
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = VetoPrimary
                    )
                } else if (state.isRemoving) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp)),
                        color = VetoError
                    )
                    Text(
                        text = stringResource(id = R.string.profile_photo_removing),
                        style = MaterialTheme.typography.labelMedium,
                        color = VetoError
                    )
                }

                // Error Banner
                if (!state.errorMessage.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_photo_error_banner"),
                        shape = RoundedCornerShape(12.dp),
                        color = VetoErrorContainer,
                        border = BorderStroke(1.dp, VetoError.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = VetoOnErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Pick from Android Photo Picker (Zero permissions required)
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VetoPrimary.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = VetoPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("profile_photo_pick_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            id = if (state.previewBitmap != null) {
                                R.string.profile_photo_choose_another
                            } else {
                                R.string.profile_photo_choose_gallery
                            }
                        ),
                        style = VetoTypography.compactButton,
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                }

                // Remove Current Photo (only when user has an existing photo)
                if (!user.avatarUrl.isNullOrBlank()) {
                    TextButton(
                        onClick = onRemoveClick,
                        enabled = !isBusy,
                        colors = ButtonDefaults.textButtonColors(contentColor = VetoError),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_photo_remove_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(id = R.string.profile_photo_remove),
                            style = VetoTypography.compactButton,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }
                }

                HorizontalDivider(color = VetoOutlineVariant, thickness = 1.dp)

                // Cancel & Save Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancelClick,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, VetoCardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = VetoTextSecondary),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("profile_photo_cancel_btn")
                    ) {
                        Text(
                            text = stringResource(id = R.string.profile_photo_cancel),
                            style = VetoTypography.compactButton,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }

                    Button(
                        onClick = onSaveClick,
                        enabled = state.processedJpegBytes != null && !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VetoPrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("profile_photo_save_btn")
                    ) {
                        Text(
                            text = stringResource(id = R.string.profile_photo_save),
                            style = VetoTypography.compactButton,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }
}
