package com.datawaves.musicapp

import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.datawaves.musicapp.data.model.Song
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

private val auth = FirebaseAuth.getInstance()
private val database = FirebaseDatabase.getInstance().reference

@Composable
fun ProfileScreen(
    navController: NavController,
    musicPlayerViewModel: MusicPlayerViewModel
) {
    val context = LocalContext.current
    val firestore = Firebase.firestore
    val userId = auth.currentUser?.uid
    val currentUser = auth.currentUser

    val currentSong by musicPlayerViewModel.currentSong.collectAsState()
    val isPlaying by musicPlayerViewModel.isPlaying.collectAsState()

    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var photoUrl by remember { mutableStateOf<String?>(null) }
    var preferredLanguages by remember { mutableStateOf(listOf<String>()) }
    var showEditProfile by remember { mutableStateOf(false) }
    var showLanguageSelection by remember { mutableStateOf(false) }
    var showHelpScreen by remember { mutableStateOf(false) }

    val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
    val randomSuffix = remember { Random.nextInt(1000, 9999) }
    val usernamePrefixes = listOf("MusicLover", "SoundWave", "MelodyFan", "TuneMaster", "RhythmKing", "AudioPhile", "BeatLover", "HarmonySeeker")
    val generatedUsername = remember {
        val randomPrefix = usernamePrefixes.random()
        "$randomPrefix${androidId.takeLast(3)}$randomSuffix"
    }

    LaunchedEffect(userId) {
        userId?.let {
            photoUrl = currentUser?.photoUrl?.toString()
            try {
                val snapshot = database.child("users").child(it).get().await()
                name = snapshot.child("name").value?.toString() ?: (currentUser?.displayName ?: "")
                email = snapshot.child("email").value?.toString() ?: (currentUser?.email ?: "")
                gender = snapshot.child("gender").value?.toString() ?: ""
                username = snapshot.child("username").value?.toString() ?: generatedUsername

                preferredLanguages = snapshot.child("preferredLanguages").children.mapNotNull { it.value?.toString() }

                if (!snapshot.hasChild("username")) {
                    database.child("users").child(it).child("username").setValue(generatedUsername)
                }
                if (!snapshot.hasChild("photoUrl") && photoUrl != null) {
                    database.child("users").child(it).child("photoUrl").setValue(photoUrl)
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Error loading profile: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    when {
        showEditProfile -> EditProfileScreen(
            name = name,
            email = email,
            gender = gender,
            photoUrl = photoUrl,
            onBack = { showEditProfile = false },
            onUpdate = { newName, newGender ->
                userId?.let {
                    val updates = mapOf(
                        "name" to newName,
                        "gender" to newGender,
                        "lastActive" to System.currentTimeMillis()
                    )
                    database.child("users").child(it).updateChildren(updates).addOnSuccessListener {
                        firestore.collection("users").document(userId).update(updates).addOnCompleteListener {
                            name = newName
                            gender = newGender
                            showEditProfile = false
                            Toast.makeText(context, "Profile updated successfully", Toast.LENGTH_SHORT).show()
                        }
                    }.addOnFailureListener {
                        Toast.makeText(context, "Failed to update profile", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )

        showLanguageSelection -> LanguageSelectionScreen(
            onLanguagesSelected = {
                showLanguageSelection = false
                userId?.let {
                    database.child("users").child(it).get().addOnSuccessListener { snapshot ->
                        preferredLanguages = snapshot.child("preferredLanguages").children.mapNotNull { it.value?.toString() }
                    }
                }
            }
        )

        showHelpScreen -> HelpScreen(onNavigateBack = { showHelpScreen = false })

        else -> ProfileContent(
            navController,
            name,
            email,
            username,
            gender,
            photoUrl,
            preferredLanguages,
            onEdit = { showEditProfile = true },
            onLang = { showLanguageSelection = true },
            onHelp = { showHelpScreen = true },
            onLogout = {
                auth.signOut()
                GoogleSignIn.getClient(context, GoogleSignInOptions.DEFAULT_SIGN_IN).signOut()
                navController.navigate("complete_profile") {
                    popUpTo("main") { inclusive = true }
                }
            },
            currentSong,
            isPlaying,
            musicPlayerViewModel,
            navController
        )
    }
}

@Composable
fun ProfileContent(
    navController: NavController,
    name: String,
    email: String,
    username: String,
    gender: String,
    photoUrl: String?,
    preferredLanguages: List<String>,
    onEdit: () -> Unit,
    onLang: () -> Unit,
    onHelp: () -> Unit,
    onLogout: () -> Unit,
    currentSong: Song?,
    isPlaying: Boolean,
    musicPlayerViewModel: MusicPlayerViewModel,
    navController2: NavController
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 24.dp)
                .padding(bottom = if (currentSong != null) 72.dp else 0.dp)
        ) {
            Spacer(modifier = Modifier.height(48.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(24.dp).clickable { navController.navigate("main") })
                Spacer(modifier = Modifier.width(16.dp))
                Text("Profile", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
            }
            Spacer(modifier = Modifier.height(32.dp))
            Box(modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (photoUrl != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current).data(photoUrl).crossfade(true).build(),
                            contentDescription = "Profile Picture",
                            modifier = Modifier.size(96.dp).clip(CircleShape),
                            contentScale = ContentScale.Crop,
                            error = painterResource(id = R.drawable.ic_person_placeholder),
                            placeholder = painterResource(id = R.drawable.ic_person_placeholder)
                        )
                    } else {
                        Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Box(
                    modifier = Modifier.align(Alignment.BottomEnd).size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable {
                    },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Avatar", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(name.ifEmpty { "User" }, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), modifier = Modifier.align(Alignment.CenterHorizontally))
            Text("@$username", style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.secondary), modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(modifier = Modifier.height(32.dp))
            Button(
                onClick = {},
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(64.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Get Premium Plan", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Unlock all features", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f), fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
            Spacer(modifier = Modifier.height(32.dp))
            ProfileOption(Icons.Default.Person, "Your profile") { onEdit() }
            ProfileOption(Icons.Default.Language, "Preferred Languages", preferredLanguages.joinToString().ifEmpty { "Not configured" }) { onLang() }
            ProfileOption(Icons.Default.Download, "Downloaded Music") { navController2.navigate("download") }
            ProfileOption(Icons.Default.Help, "Help & Support") { onHelp() }
            Spacer(modifier = Modifier.height(24.dp))
            OutlinedButton(
                onClick = onLogout,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Default.ExitToApp, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Logout", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.error) }
            Spacer(modifier = Modifier.height(48.dp)) }
        if (currentSong != null) {
            MiniPlayer(
                currentSong = currentSong,
                isPlaying = isPlaying,
                onPlayPauseClick = { musicPlayerViewModel.togglePlayPause() },
                onPreviousClick = { musicPlayerViewModel.playPrevious() },
                onNextClick = { musicPlayerViewModel.playNext() },
                onPlayerClick = { navController2.navigate("music_player") },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) } } }
@Composable
fun ProfileOption(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.secondary))
            }
        }
        Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    name: String,
    email: String,
    gender: String,
    photoUrl: String?,
    onBack: () -> Unit,
    onUpdate: (String, String) -> Unit
) {
    val context = LocalContext.current
    var editableName by remember { mutableStateOf(name) }
    var editableGender by remember { mutableStateOf(gender) }
    var expanded by remember { mutableStateOf(false) }

    val genderOptions = listOf("Male", "Female", "Other", "Prefer not to say")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp)
    ) {
        Spacer(modifier = Modifier.height(48.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(24.dp).clickable { onBack() }
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = "Edit Profile",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        Box(modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Box(
                modifier = Modifier.size(96.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                if (photoUrl != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context).data(photoUrl).crossfade(true).build(),
                        contentDescription = "Profile Picture",
                        modifier = Modifier.size(96.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                        error = painterResource(id = R.drawable.ic_person_placeholder),
                        placeholder = painterResource(id = R.drawable.ic_person_placeholder)
                    )
                } else {
                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
            Box(
                modifier = Modifier.align(Alignment.BottomEnd).size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable {
                    Toast.makeText(context, "Profile picture synced from Google", Toast.LENGTH_SHORT).show()
                },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Edit, contentDescription = "Edit Avatar", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        Text("Name", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = editableName,
            onValueChange = { editableName = it },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f),
                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                unfocusedTextColor = MaterialTheme.colorScheme.onBackground
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text("Email", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = email,
            onValueChange = {},
            readOnly = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f),
                unfocusedBorderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f),
                focusedTextColor = MaterialTheme.colorScheme.secondary,
                unfocusedTextColor = MaterialTheme.colorScheme.secondary
            )
        )
        Text("Synced from Google account", style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.secondary, fontStyle = FontStyle.Italic), modifier = Modifier.padding(top = 4.dp))

        Spacer(modifier = Modifier.height(16.dp))

        Text("Gender", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
        Spacer(modifier = Modifier.height(8.dp))
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
            OutlinedTextField(
                value = editableGender,
                onValueChange = {},
                readOnly = true,
                placeholder = { Text("Select Gender", color = MaterialTheme.colorScheme.secondary) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f),
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground
                )
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                genderOptions.forEach { option ->
                    DropdownMenuItem(text = { Text(option, color = MaterialTheme.colorScheme.onBackground) }, onClick = {
                        editableGender = option
                        expanded = false
                    })
                }
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        Button(
            onClick = { onUpdate(editableName, editableGender) },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Text("Update", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onPrimary) }
        Spacer(modifier = Modifier.height(32.dp)) } }