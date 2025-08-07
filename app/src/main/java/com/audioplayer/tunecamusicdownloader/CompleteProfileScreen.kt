package com.audioplayer.tunecamusicdownloader

import android.app.Activity
import android.content.Context
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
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

    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.voicemail))
    val progress by animateLottieCompositionAsState(
        composition,
        iterations = LottieConstants.IterateForever
    )

    LaunchedEffect(Unit) {
        locationService.getDeviceIpAndLocation().fold(
            onSuccess = {
                userIp = it.ip
                userLocation = it.location },
            onFailure = { Log.e("CompleteProfile", "Failed to get IP: ${it.message}") }) }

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
                    setLoading = { loading -> isLoading = loading })
            } catch (e: ApiException) {
                Log.e("CompleteProfile", "Google sign-in failed: ${e.message}")
                isLoading = false
                Toast.makeText(context, "Google sign-in failed: ${e.message}", Toast.LENGTH_LONG).show() }
        } else {
            isLoading = false
            Log.d("CompleteProfile", "Google sign-in cancelled") } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LottieAnimation(
                    composition = composition,
                    progress = { progress },
                    modifier = Modifier
                        .size(500.dp)
                        .padding(top = 40.dp, bottom = 24.dp)
                )

                Text(
                    text = "Discover Your",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Light,
                    color = Color(0xFF6366F1),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                Text(
                    text = "Sonic Universe",
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF1E293B),
                    textAlign = TextAlign.Center,
                    letterSpacing = (-0.5).sp,
                    modifier = Modifier.padding(bottom = 24.dp)
                )

                Box(
                    modifier = Modifier
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFFFFFFFF),
                                    Color(0xFFFFFFFF)
                                )
                            ),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Text(
                        text = "Stream unlimited music, create personalized playlists, and explore new artists in one beautiful app designed for music lovers.",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF474545),
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp,
                        letterSpacing = 0.2.sp) }
                Spacer(modifier = Modifier.height(8.dp)) }
            Column {
                Button(
                    onClick = {
                        if (!isLoginMode && (name.isEmpty() || gender.isEmpty())) {
                            Toast.makeText(context, "Please fill all fields", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        isLoading = true
                        googleSignInLauncher.launch(googleSignInClient.signInIntent)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp),
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF4F46E5),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(25.dp)
                                .background(Color(0xFF4F46E5), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.google),
                                contentDescription = "Google Logo",
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Continue with Google",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium) } }
                Spacer(modifier = Modifier.height(72.dp)) } }
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.9f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(
                            color = Color(0xFF6C63FF),
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    } } } } } }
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
                                    popUpTo("complete_profile") { inclusive = true } } } }
                        .addOnFailureListener { exception ->
                            Log.e("CompleteProfile", "Failed to check language configuration: ${exception.message}")
                            setLoading(false)
                            Toast.makeText(context, "Welcome back!", Toast.LENGTH_SHORT).show()
                            navController.navigate("language_selection") {
                                popUpTo("complete_profile") { inclusive = true } } } }
            } else {
                Log.e("CompleteProfile", " Firebase auth failed: ${task.exception?.message}")
                setLoading(false)
                Toast.makeText(context, "Authentication failed: ${task.exception?.message}", Toast.LENGTH_LONG).show() } } }