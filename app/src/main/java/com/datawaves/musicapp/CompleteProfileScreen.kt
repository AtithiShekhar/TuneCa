package com.datawaves.musicapp

import android.app.Activity
import android.content.Context
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore

private val auth by lazy { FirebaseAuth.getInstance() }
private val database by lazy { FirebaseDatabase.getInstance().reference }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompleteProfileScreen(navController: NavController) {
    val context = LocalContext.current
    val firestore = remember { FirebaseApp.initializeApp(context); com.google.firebase.Firebase.firestore }
    val locationService = remember { LocationService() }
    val googleSignInOptions = remember {
        GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken("895236597911-0ndl626ev5ufdidqtrm6kg0nrbvk1ic2.apps.googleusercontent.com")
            .requestEmail()
            .build()

    }
    val googleSignInClient = remember { GoogleSignIn.getClient(context, googleSignInOptions) }
    var isLoginMode by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var userLocation by remember { mutableStateOf("") }
    var userIp by remember { mutableStateOf("") }
    val genderOptions = remember { listOf("Male", "Female", "Other", "Prefer not to say") }
    val androidId = remember { Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) }
    val generatedUsername = remember { "MusicLover${androidId.takeLast(6)}" }

    LaunchedEffect(Unit) {
        locationService.getDeviceIpAndLocation().fold(
            onSuccess = {
                userIp = it.ip
                userLocation = it.location
            },
            onFailure = { Log.e("CompleteProfile", "Failed to get IP: ${it.message}") }
        ) }
    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                firebaseAuthWithGoogle(
                    idToken = account.idToken!!,
                    context = context,
                    navController = navController,
                    firestore = firestore,
                    database = database,
                    generatedUsername = generatedUsername,
                    userIp = userIp,
                    userLocation = userLocation,
                    name = name,
                    gender = gender,
                    isLoginMode = isLoginMode,
                    setLoading = { loading -> isLoading = loading }
                )
            } catch (e: ApiException) {
                Log.e("CompleteProfile", "Google sign-in failed: ${e.message}")
                isLoading = false
                Toast.makeText(context, "Google sign-in failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        } else {
            isLoading = false
            Log.d("CompleteProfile", "Google sign-in cancelled") } }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )))) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(80.dp))

            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(CircleShape)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                            ))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = "Music App",
                    modifier = Modifier.size(50.dp),
                    tint = MaterialTheme.colorScheme.onPrimary
                ) }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = if (isLoginMode) "Welcome Back!" else "Join the Beat",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isLoginMode) "Sign in to continue your musical journey" else "Create your account and discover amazing music",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.secondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(40.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    if (!isLoginMode) {
                        Text("Full Name", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            placeholder = { Text("Enter your full name") },
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = { Icon(Icons.Default.Person, null) },
                            shape = RoundedCornerShape(16.dp)
                        )
                        Spacer(modifier = Modifier.height(20.dp))

                        Text("Gender", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        ExposedDropdownMenuBox(
                            expanded = expanded,
                            onExpandedChange = { expanded = !expanded }
                        ) {
                            OutlinedTextField(
                                value = gender,
                                onValueChange = {},
                                readOnly = true,
                                placeholder = { Text("Select your gender") },
                                leadingIcon = { Icon(Icons.Default.Person, null) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                                modifier = Modifier.fillMaxWidth().menuAnchor(),
                                shape = RoundedCornerShape(16.dp)
                            )
                            ExposedDropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                                genderOptions.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option) },
                                        onClick = {
                                            gender = option
                                            expanded = false
                                        }) } } }
                        Spacer(modifier = Modifier.height(32.dp))
                    }

                    Button(
                        onClick = {
                            if (!isLoginMode && (name.isEmpty() || gender.isEmpty())) {
                                Toast.makeText(context, "Please fill all fields", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            isLoading = true
                            googleSignInLauncher.launch(googleSignInClient.signInIntent)
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f))
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Box(
                                modifier = Modifier.size(20.dp).background(Color(0xFF4285F4), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("G", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = if (isLoginMode) "Sign in with Google" else "Sign up with Google",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            ) } } } }
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.clickable { if (!isLoading) isLoginMode = !isLoginMode }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (isLoginMode) "Don't have an account?" else "Already have an account?",
                    color = MaterialTheme.colorScheme.secondary,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isLoginMode) "Sign Up" else "Sign In",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(40.dp))
        }
        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (isLoginMode) "Signing in with Google..." else "Creating account with Google...",
                            color = MaterialTheme.colorScheme.onSurface
                        ) } } } } } }
private fun firebaseAuthWithGoogle(
    idToken: String,
    context: Context,
    navController: NavController,
    firestore: FirebaseFirestore,
    database: DatabaseReference,
    generatedUsername: String,
    userIp: String,
    userLocation: String,
    name: String,
    gender: String,
    isLoginMode: Boolean,
    setLoading: (Boolean) -> Unit
) {
    val credential = GoogleAuthProvider.getCredential(idToken, null)
    FirebaseAuth.getInstance().signInWithCredential(credential)
        .addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val user = task.result?.user
                val isNewUser = task.result?.additionalUserInfo?.isNewUser == true

                Log.d("CompleteProfile", " Google auth successful for user: ${user?.uid}, isNewUser: $isNewUser")

                if (isNewUser || !isLoginMode) {
                    val userId = user?.uid ?: return@addOnCompleteListener

                    val finalName = if (!isLoginMode && name.isNotEmpty()) name else (user.displayName ?: "")
                    val finalGender = if (!isLoginMode && gender.isNotEmpty()) gender else ""

                    val userMap = mapOf(
                        "name" to finalName,
                        "gender" to finalGender,
                        "email" to (user.email ?: ""),
                        "username" to generatedUsername,
                        "preferredLanguages" to emptyList<String>(),
                        "ipAddress" to userIp,
                        "location" to userLocation,
                        "createdAt" to System.currentTimeMillis(),
                        "lastActive" to System.currentTimeMillis(),
                        "languagesConfigured" to false,
                        "photoUrl" to (user.photoUrl?.toString() ?: "")
                    )

                    Log.d("CompleteProfile", "Saving new user data to Firebase...")
                    database.child("users").child(userId).setValue(userMap)
                        .addOnSuccessListener {
                            Log.d("CompleteProfile", "User data saved to Realtime Database")
                            firestore.collection("users").document(userId)
                                .set(userMap)
                                .addOnSuccessListener {
                                    Log.d("CompleteProfile", "User data saved to Firestore")
                                    setLoading(false)
                                    Toast.makeText(context, "Account created successfully!", Toast.LENGTH_SHORT).show()
                                    navController.navigate("language_selection") {
                                        popUpTo("complete_profile") { inclusive = true }
                                    }
                                }
                                .addOnFailureListener { firestoreException ->
                                    Log.e("CompleteProfile", "Firestore save failed: ${firestoreException.message}")
                                    setLoading(false)
                                    Toast.makeText(context, "Account created successfully!", Toast.LENGTH_SHORT).show()
                                    navController.navigate("language_selection") {
                                        popUpTo("complete_profile") { inclusive = true }
                                    }
                                }
                        }
                        .addOnFailureListener { dbException ->
                            Log.e("CompleteProfile", "❌ Database save failed: ${dbException.message}")
                            setLoading(false)
                            Toast.makeText(context, "Failed to create account", Toast.LENGTH_LONG).show()
                        }
                } else {
                    val userId = user?.uid ?: return@addOnCompleteListener

                    database.child("users").child(userId).child("lastActive").setValue(System.currentTimeMillis())

                    database.child("users").child(userId).child("languagesConfigured")
                        .get()
                        .addOnSuccessListener { snapshot ->
                            val languagesConfigured = snapshot.getValue(Boolean::class.java) ?: false
                            setLoading(false)

                            if (languagesConfigured) {
                                Toast.makeText(context, "Welcome back!", Toast.LENGTH_SHORT).show()
                                navController.navigate("main") {
                                    popUpTo("complete_profile") { inclusive = true }
                                }
                            } else {
                                Toast.makeText(context, "Please select your preferred languages.", Toast.LENGTH_SHORT).show()
                                navController.navigate("language_selection") {
                                    popUpTo("complete_profile") { inclusive = true }
                                }
                            }
                        }
                        .addOnFailureListener { exception ->
                            Log.e("CompleteProfile", "Failed to check language configuration: ${exception.message}")
                            setLoading(false)
                            Toast.makeText(context, "Welcome back!", Toast.LENGTH_SHORT).show()
                            navController.navigate("language_selection") {
                                popUpTo("complete_profile") { inclusive = true }
                            }
                        }
                }
            } else {
                Log.e("CompleteProfile", " Firebase auth failed: ${task.exception?.message}")
                setLoading(false)
                Toast.makeText(context, "Authentication failed: ${task.exception?.message}", Toast.LENGTH_LONG).show()
            } } }