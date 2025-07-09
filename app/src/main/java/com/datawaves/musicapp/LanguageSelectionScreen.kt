package com.datawaves.musicapp

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

private val auth by lazy { FirebaseAuth.getInstance() }
private val database by lazy { FirebaseDatabase.getInstance().reference }

@Composable
fun LanguageSelectionScreen(onLanguagesSelected: (List<String>) -> Unit) {
    val context = LocalContext.current
    var selectedLanguages by remember { mutableStateOf(setOf<String>()) }
    var isLoading by remember { mutableStateOf(false) }
    val languageOptions = remember {
        listOf("Hindi", "English", "Punjabi", "Tamil", "Telugu", "Marathi", "Bengali", "Gujarati", "Kannada", "Malayalam", "Urdu", "Bhojpuri") }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        MaterialTheme.colorScheme.background
                    )))) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(80.dp))
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                            ))),
                contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.Language,
                    contentDescription = null,
                    modifier = Modifier.size(60.dp),
                    tint = MaterialTheme.colorScheme.onPrimary) }
            Spacer(Modifier.height(32.dp))
            Text(
                text = "Choose Your Languages",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Select the languages you prefer for your music experience. You can always change this later.",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.secondary,
                textAlign = TextAlign.Center,
                lineHeight = 24.sp)
            Spacer(Modifier.height(48.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)),
                elevation = CardDefaults.cardElevation(8.dp)) {
                Column(Modifier.padding(24.dp)) {
                    Text("Preferred Languages", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text("Select at least one language to continue", fontSize = 14.sp, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(20.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.height(300.dp),
                        contentPadding = PaddingValues(4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(languageOptions) { language ->
                            val selected = selectedLanguages.contains(language)
                            FilterChip(
                                onClick = {
                                    selectedLanguages = if (selected) selectedLanguages - language else selectedLanguages + language
                                },
                                label = {
                                    Text(
                                        language,
                                        fontSize = 14.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    ) },
                                selected = selected,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    labelColor = MaterialTheme.colorScheme.onSurface
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)
                                ),
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onPrimary
                                        ) }
                                } else null) } }
                    Spacer(Modifier.height(24.dp))
                    if (selectedLanguages.isNotEmpty()) {
                        Text(
                            text = "${selectedLanguages.size} language${if (selectedLanguages.size > 1) "s" else ""} selected",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                        Spacer(Modifier.height(16.dp)) }
                    Button(
                        onClick = {
                            if (selectedLanguages.isEmpty()) {
                                Toast.makeText(context, "Please select at least one language", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            auth.currentUser?.uid?.let { userId ->
                                isLoading = true
                                val updates = mapOf(
                                    "preferredLanguages" to selectedLanguages.toList(),
                                    "languagesConfigured" to true,
                                    "lastActive" to System.currentTimeMillis()
                                )
                                database.child("users").child(userId).updateChildren(updates)
                                    .addOnSuccessListener {
                                        isLoading = false
                                        Toast.makeText(context, "Languages saved successfully!", Toast.LENGTH_SHORT).show()
                                        onLanguagesSelected(selectedLanguages.toList())
                                    }
                                    .addOnFailureListener {
                                        isLoading = false
                                        Toast.makeText(context, "Failed to save languages", Toast.LENGTH_SHORT).show()
                                    }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        enabled = !isLoading && selectedLanguages.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            disabledContainerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)
                        ),
                        shape = RoundedCornerShape(16.dp)) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("Continue", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onPrimary)
                        } } } }
            Spacer(Modifier.height(24.dp))
            TextButton(
                onClick = {
                    auth.currentUser?.uid?.let { userId ->
                        isLoading = true
                        val updates = mapOf(
                            "preferredLanguages" to listOf("English"),
                            "languagesConfigured" to true,
                            "lastActive" to System.currentTimeMillis()
                        )
                        database.child("users").child(userId).updateChildren(updates)
                            .addOnSuccessListener {
                                isLoading = false
                                Toast.makeText(context, "Skipped language selection", Toast.LENGTH_SHORT).show()
                                onLanguagesSelected(listOf("English"))
                            }
                            .addOnFailureListener {
                                isLoading = false
                                Toast.makeText(context, "Failed to skip language selection", Toast.LENGTH_SHORT).show() } } },
                enabled = !isLoading) {
                Text("Skip for now", color = MaterialTheme.colorScheme.secondary, fontSize = 14.sp) }
            Spacer(Modifier.height(40.dp)) }
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f)),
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
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Saving your preferences...", color = MaterialTheme.colorScheme.onSurface)
                    } } } } } }
