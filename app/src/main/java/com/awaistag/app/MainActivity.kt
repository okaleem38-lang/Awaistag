package com.awaistag.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot

private const val OWNER_EMAIL = "okaleem38@gmail.com"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                OwnerAdminApp()
            }
        }
    }
}

@Composable
fun OwnerAdminApp() {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }

    var currentUser by remember { mutableStateOf(auth.currentUser) }
    var verified by remember {
        mutableStateOf(auth.currentUser?.isEmailVerified == true)
    }

    var email by remember { mutableStateOf(OWNER_EMAIL) }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var showForgot by remember { mutableStateOf(false) }

    if (currentUser == null) {
        LoginScreen(
            email = email,
            password = password,
            message = message,
            loading = loading,
            showForgot = showForgot,
            onEmailChange = { email = it },
            onPasswordChange = { password = it },
            onForgotClick = { showForgot = true },
            onBackLogin = { showForgot = false },
            onLogin = {
                if (email.trim().lowercase() != OWNER_EMAIL) {
                    message = "Owner email is required."
                } else if (password.isBlank()) {
                    message = "Password enter karein."
                } else {
                    loading = true
                    message = ""

                    auth.signInWithEmailAndPassword(
                        email.trim(),
                        password
                    ).addOnCompleteListener { task ->
                        loading = false

                        if (task.isSuccessful) {
                            val user = auth.currentUser

                            if (user?.email.equals(
                                    OWNER_EMAIL,
                                    ignoreCase = true
                                )
                            ) {
                                currentUser = user
                                verified = user?.isEmailVerified == true

                                if (user != null && !verified) {
                                    user.sendEmailVerification()
                                        .addOnSuccessListener {
                                            message =
                                                "Verification email bhej di gayi hai. Inbox aur spam check karein."
                                        }
                                        .addOnFailureListener {
                                            message =
                                                it.localizedMessage ?: "Email send nahi hui."
                                        }
                                }
                            } else {
                                auth.signOut()
                                currentUser = null
                                message = "Yeh Owner account nahi hai."
                            }
                        } else {
                            message = task.exception?.localizedMessage
                                ?: "Login failed."
                        }
                    }
                }
            },
            onForgot = {
                if (email.trim().lowercase() != OWNER_EMAIL) {
                    message = "Owner email enter karein."
                } else {
                    loading = true
                    auth.sendPasswordResetEmail(email.trim())
                        .addOnCompleteListener { task ->
                            loading = false
                            message = if (task.isSuccessful) {
                                "Password reset email send ho gayi."
                            } else {
                                task.exception?.localizedMessage
                                    ?: "Reset email send nahi hui."
                            }
                        }
                }
            }
        )
    } else if (!verified) {
        VerificationScreen(
            email = currentUser?.email ?: OWNER_EMAIL,
            message = message,
            onResend = {
                loading = true
                currentUser?.sendEmailVerification()
                    ?.addOnCompleteListener { task ->
                        loading = false
                        message = if (task.isSuccessful) {
                            "Verification email dobara send ho gayi."
                        } else {
                            task.exception?.localizedMessage
                                ?: "Email send nahi hui."
                        }
                    }
            },
            onCheck = {
                loading = true
                currentUser?.reload()?.addOnCompleteListener {
                    val refreshedUser = auth.currentUser
                    refreshedUser?.getIdToken(true)
                        ?.addOnCompleteListener {
                            loading = false
                            verified =
                                auth.currentUser?.isEmailVerified == true
                            currentUser = auth.currentUser

                            message = if (verified) {
                                "Email verified. Welcome Owner!"
                            } else {
                                "Abhi verification confirm nahi hui. Email link open karke dobara check karein."
                            }
                        }
                }
            },
            onLogout = {
                auth.signOut()
                currentUser = null
                verified = false
                message = ""
            },
            loading = loading
        )
    } else {
        AdminDashboard(
            db = db,
            onLogout = {
                auth.signOut()
                currentUser = null
                verified = false
                message = ""
            }
        )
    }
}

@Composable
fun LoginScreen(
    email: String,
    password: String,
    message: String,
    loading: Boolean,
    showForgot: Boolean,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onForgotClick: () -> Unit,
    onBackLogin: () -> Unit,
    onLogin: () -> Unit,
    onForgot: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "Awaistag Owner Admin",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = email,
            onValueChange = onEmailChange,
            label = { Text("Owner Email") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email
            )
        )

        if (!showForgot) {
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                label = { Text("Password") },
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password
                )
            )

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = onLogin,
                enabled = !loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (loading) "Please wait..." else "Owner Login")
            }

            TextButton(onClick = onForgotClick) {
                Text("Forgot Password?")
            }
        } else {
            Spacer(Modifier.height(16.dp))

            Button(
                onClick = onForgot,
                enabled = !loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Send Reset Email")
            }

            TextButton(onClick = onBackLogin) {
                Text("Back to Login")
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(message)
    }
}

@Composable
fun VerificationScreen(
    email: String,
    message: String,
    onResend: () -> Unit,
    onCheck: () -> Unit,
    onLogout: () -> Unit,
    loading: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "Verify Owner Email",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(Modifier.height(12.dp))

        Text("Verification link is email par bheji gayi hai:")
        Text(email)

        Spacer(Modifier.height(16.dp))

        Button(
            onClick = onResend,
            enabled = !loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Resend Verification Email")
        }

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = onCheck,
            enabled = !loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("I Have Verified My Email")
        }

        Spacer(Modifier.height(12.dp))
        Text(message)

        TextButton(onClick = onLogout) {
            Text("Logout")
        }
    }
}

@Composable
fun AdminDashboard(
    db: FirebaseFirestore,
    onLogout: () -> Unit
) {
    val collections = listOf(
        "products",
        "sellers",
        "customers",
        "orders",
        "offers",
        "settings"
    )

    var selectedCollection by remember { mutableStateOf("products") }
    var records by remember { mutableStateOf<List<AdminRecord>>(emptyList()) }
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    fun refreshAll() {
        loading = true
        db.collection(selectedCollection).get()
            .addOnSuccessListener { result ->
                records = result.documents.map { document ->
                    AdminRecord(
                        id = document.id,
                        title = document.getString("name")
                            ?: document.getString("title")
                            ?: document.getString("email")
                            ?: document.id,
                        details = document.getString("status")
                            ?: document.getString("description")
                            ?: ""
                    )
                }
                loading = false
                message = "${records.size} records loaded."
            }
            .addOnFailureListener {
                loading = false
                message = it.localizedMessage ?: "Data load failed."
            }
    }

    LaunchedEffect(selectedCollection) {
        refreshAll()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Awaistag Admin",
                style = MaterialTheme.typography.headlineSmall
            )
            TextButton(onClick = onLogout) {
                Text("Logout")
            }
        }

        Spacer(Modifier.height(12.dp))

        Text("Owner: $OWNER_EMAIL")

        Spacer(Modifier.height(12.dp))

        Text("Select Collection")

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(55.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    collections.forEach { collection ->
                        FilterChip(
                            selected = selectedCollection == collection,
                            onClick = {
                                selectedCollection = collection
                            },
                            label = { Text(collection) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { refreshAll() }) {
                Text("Refresh")
            }

            Button(
                onClick = { showAddDialog = true },
                enabled = selectedCollection in
                    listOf("products", "offers", "settings")
            ) {
                Text("Add New")
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(message)

        if (loading) {
            CircularProgressIndicator()
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(records, key = { it.id }) { record ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            record.title,
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (record.details.isNotBlank()) {
                            Text(record.details)
                        }

                        Text(
                            "ID: ${record.id}",
                            style = MaterialTheme.typography.bodySmall
                        )

                        TextButton(
                            onClick = {
                                db.collection(selectedCollection)
                                    .document(record.id)
                                    .delete()
                                    .addOnSuccessListener {
                                        message = "Record deleted."
                                        refreshAll()
                                    }
                                    .addOnFailureListener {
                                        message = it.localizedMessage
                                            ?: "Delete failed."
                                    }
                            }
                        ) {
                            Text("Delete")
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddRecordDialog(
            collection = selectedCollection,
            onDismiss = { showAddDialog = false },
            onSave = { name, description, price ->
                val data = hashMapOf<String, Any>(
                    "name" to name,
                    "description" to description
                )

                if (selectedCollection == "products" &&
                    price.isNotBlank()
                ) {
                    val amount = price.toDoubleOrNull()
                    if (amount == null) {
                        message = "Valid price enter karein."
                        return@AddRecordDialog
                    }
                    data["price"] = amount
                }

                db.collection(selectedCollection)
                    .add(data)
                    .addOnSuccessListener {
                        showAddDialog = false
                        message = "Record added successfully."
                        refreshAll()
                    }
                    .addOnFailureListener {
                        message = it.localizedMessage ?: "Save failed."
                    }
            }
        )
    }
}

@Composable
fun AddRecordDialog(
    collection: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add $collection") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = {
                        Text(
                            if (collection == "settings") {
                                "Setting Name"
                            } else {
                                "Name / Title"
                            }
                        )
                    }
                )

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description / Value") }
                )

                if (collection == "products") {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = { Text("Price") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(name.trim(), description.trim(), price.trim())
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

data class AdminRecord(
    val id: String,
    val title: String,
    val details: String
)
