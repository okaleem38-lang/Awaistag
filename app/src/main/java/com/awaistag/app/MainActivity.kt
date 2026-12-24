
package com.awaistag.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.DocumentSnapshot

private const val OWNER_EMAIL = "okaleem38@gmail.com"

private val adminSections = listOf(
    "Dashboard",
    "Products",
    "Sellers",
    "Customers",
    "Orders",
    "Offers",
    "Settings"
)

data class AdminRecord(
    val id: String,
    val title: String,
    val subtitle: String,
    val status: String = ""
)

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerAdminApp() {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }

    var email by remember { mutableStateOf(OWNER_EMAIL) }
    var password by remember { mutableStateOf("") }
    var loggedIn by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var section by remember { mutableStateOf("Dashboard") }

    var products by remember { mutableStateOf(listOf<AdminRecord>()) }
    var sellers by remember { mutableStateOf(listOf<AdminRecord>()) }
    var customers by remember { mutableStateOf(listOf<AdminRecord>()) }
    var orders by remember { mutableStateOf(listOf<AdminRecord>()) }
    var offers by remember { mutableStateOf(listOf<AdminRecord>()) }
    var settings by remember { mutableStateOf(listOf<AdminRecord>()) }

    var showAddDialog by remember { mutableStateOf(false) }
    var addTitle by remember { mutableStateOf("") }
    var addPrice by remember { mutableStateOf("") }
    var addDescription by remember { mutableStateOf("") }

    var selectedCollection by remember { mutableStateOf("products") }
    var selectedRecord by remember { mutableStateOf<AdminRecord?>(null) }

    fun recordsFrom(
        documents: List<DocumentSnapshot>
    ): List<AdminRecord> {
        return documents.map { doc ->
            AdminRecord(
                id = doc.id,
                title = doc.getString("name")
                    ?: doc.getString("title")
                    ?: doc.getString("email")
                    ?: doc.id,
                subtitle = doc.getString("description")
                    ?: doc.getString("price")
                    ?: doc.getString("email")
                    ?: "",
                status = doc.getString("status") ?: "Active"
            )
        }
    }

    fun loadCollection(
        collection: String,
        onLoaded: (List<AdminRecord>) -> Unit
    ) {
        db.collection(collection)
            .get()
            .addOnSuccessListener { result ->
                onLoaded(recordsFrom(result.documents))
            }
            .addOnFailureListener {
                message = "$collection load nahi ho saka: ${it.localizedMessage}"
            }
    }

    fun refreshAll() {
        loadCollection("products") { products = it }
        loadCollection("sellers") { sellers = it }
        loadCollection("customers") { customers = it }
        loadCollection("orders") { orders = it }
        loadCollection("offers") { offers = it }
        loadCollection("settings") { settings = it }
    }

    fun verifyOwner() {
        val user = auth.currentUser

        if (user == null) {
            loggedIn = false
            return
        }

        user.reload().addOnCompleteListener {
            val current = auth.currentUser

            if (
                current != null &&
                current.email.equals(OWNER_EMAIL, ignoreCase = true) &&
                current.isEmailVerified
            ) {
                loggedIn = true
                message = "Owner login successful"
                refreshAll()
            } else {
                auth.signOut()
                loggedIn = false
                message = "Verified Owner account required."
            }
        }
    }

    LaunchedEffect(Unit) {
        verifyOwner()
    }

    fun updateStatus(
        collection: String,
        record: AdminRecord,
        newStatus: String
    ) {
        db.collection(collection)
            .document(record.id)
            .update("status", newStatus)
            .addOnSuccessListener {
                message = "Status updated: $newStatus"
                refreshAll()
            }
            .addOnFailureListener {
                message = "Update failed: ${it.localizedMessage}"
            }
    }

    fun deleteRecord(
        collection: String,
        record: AdminRecord
    ) {
        db.collection(collection)
            .document(record.id)
            .delete()
            .addOnSuccessListener {
                message = "Record deleted"
                refreshAll()
            }
            .addOnFailureListener {
                message = "Delete failed: ${it.localizedMessage}"
            }
    }

    fun saveNewRecord() {
        if (addTitle.isBlank()) {
            message = "Name enter karo"
            return
        }

        val data = when (selectedCollection) {
            "products" -> {
                val price = addPrice.toDoubleOrNull()
                if (price == null || price < 0) {
                    message = "Valid price enter karo"
                    return
                }

                hashMapOf<String, Any>(
                    "name" to addTitle.trim(),
                    "price" to price,
                    "description" to addDescription,
                    "category" to "Other",
                    "stock" to 10,
                    "seller" to OWNER_EMAIL,
                    "status" to "Active"
                )
            }

            "offers" -> hashMapOf(
                "title" to addTitle.trim(),
                "description" to addDescription,
                "status" to "Active"
            )

            else -> hashMapOf(
                "title" to addTitle.trim(),
                "description" to addDescription,
                "status" to "Active"
            )
        }

        db.collection(selectedCollection)
            .add(data)
            .addOnSuccessListener {
                message = "New record added"
                showAddDialog = false
                addTitle = ""
                addPrice = ""
                addDescription = ""
                refreshAll()
            }
            .addOnFailureListener {
                message = "Save failed: ${it.localizedMessage}"
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "AWAISTAG",
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Owner Super Admin",
                            fontSize = 11.sp
                        )
                    }
                },
                actions = {
                    if (loggedIn) {
                        TextButton(
                            onClick = {
                                auth.signOut()
                                loggedIn = false
                                password = ""
                                message = "Logged out"
                            }
                        ) {
                            Text("Logout")
                        }
                    }
                }
            )
        }
    ) { padding ->

        if (!loggedIn) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(22.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    "Owner Login",
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold
                )
                Text("Awaistag Master Control Panel")

                Spacer(Modifier.height(20.dp))

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Owner Email") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(Modifier.height(14.dp))

                Button(
                    onClick = {
                        if (!email.trim().equals(OWNER_EMAIL, true)) {
                            message = "Owner email allowed nahi hai"
                        } else if (password.isBlank()) {
                            message = "Password enter karo"
                        } else {
                            loading = true
                            auth.signInWithEmailAndPassword(
                                OWNER_EMAIL,
                                password
                            ).addOnCompleteListener { task ->
                                loading = false
                                password = ""

                                if (task.isSuccessful) {
                                    verifyOwner()
                                } else {
                                    message = task.exception?.localizedMessage
                                        ?: "Login failed"
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !loading
                ) {
                    Text(if (loading) "Please wait..." else "Secure Owner Login")
                }

                TextButton(
                    onClick = {
                        auth.sendPasswordResetEmail(OWNER_EMAIL)
                            .addOnSuccessListener {
                                message = "Password reset email sent"
                            }
                            .addOnFailureListener {
                                message = it.localizedMessage ?: "Reset failed"
                            }
                    }
                ) {
                    Text("Forgot Password?")
                }

                if (message.isNotBlank()) {
                    Text(message, color = MaterialTheme.colorScheme.error)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(
                        "Welcome, Owner",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(OWNER_EMAIL, fontSize = 12.sp)
                }

                ScrollableTabRow(
                    selectedTabIndex = adminSections.indexOf(section)
                        .coerceAtLeast(0)
                ) {
                    adminSections.forEach { tab ->
                        Tab(
                            selected = section == tab,
                            onClick = { section = tab },
                            text = { Text(tab) }
                        )
                    }
                }

                when (section) {
                    "Dashboard" -> {
                        LazyColumn(
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            item {
                                Text(
                                    "Platform Overview",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(10.dp))
                                AdminStat("Products", products.size)
                                AdminStat("Sellers", sellers.size)
                                AdminStat("Customers", customers.size)
                                AdminStat("Orders", orders.size)
                                AdminStat("Offers", offers.size)
                                AdminStat("Settings", settings.size)

                                Button(
                                    onClick = { refreshAll() },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Refresh All Data")
                                }
                            }
                        }
                    }

                    "Products" -> {
                        AdminListScreen(
                            title = "Product Management",
                            records = products,
                            addLabel = "Add Product",
                            onAdd = {
                                selectedCollection = "products"
                                showAddDialog = true
                            },
                            onDelete = {
                                deleteRecord("products", it)
                            },
                            onStatus = {
                                updateStatus(
                                    "products",
                                    it,
                                    if (it.status == "Active") "Hidden" else "Active"
                                )
                            }
                        )
                    }

                    "Sellers" -> {
                        AdminListScreen(
                            title = "Seller Management",
                            records = sellers,
                            addLabel = "Refresh Sellers",
                            onAdd = { loadCollection("sellers") { sellers = it } },
                            onDelete = {
                                deleteRecord("sellers", it)
                            },
                            onStatus = {
                                updateStatus(
                                    "sellers",
                                    it,
                                    if (it.status == "Approved") "Blocked" else "Approved"
                                )
                            },
                            statusButton = true
                        )
                    }

                    "Customers" -> {
                        AdminListScreen(
                            title = "Customer Management",
                            records = customers,
                            addLabel = "Refresh Customers",
                            onAdd = {
                                loadCollection("customers") { customers = it }
                            },
                            onDelete = {
                                deleteRecord("customers", it)
                            },
                            onStatus = {
                                updateStatus(
                                    "customers",
                                    it,
                                    if (it.status == "Blocked") "Active" else "Blocked"
                                )
                            },
                            statusButton = true
                        )
                    }

                    "Orders" -> {
                        AdminListScreen(
                            title = "Order Management",
                            records = orders,
                            addLabel = "Refresh Orders",
                            onAdd = {
                                loadCollection("orders") { orders = it }
                            },
                            onDelete = {
                                deleteRecord("orders", it)
                            },
                            onStatus = {
                                updateStatus(
                                    "orders",
                                    it,
                                    nextOrderStatus(it.status)
                                )
                            },
                            statusButton = true,
                            statusLabel = "Next Status"
                        )
                    }

                    "Offers" -> {
                        AdminListScreen(
                            title = "Offers & Coupons",
                            records = offers,
                            addLabel = "Add Offer",
                            onAdd = {
                                selectedCollection = "offers"
                                showAddDialog = true
                            },
                            onDelete = {
                                deleteRecord("offers", it)
                            },
                            onStatus = {
                                updateStatus(
                                    "offers",
                                    it,
                                    if (it.status == "Active") "Inactive" else "Active"
                                )
                            }
                        )
                    }

                    "Settings" -> {
                        AdminListScreen(
                            title = "Platform Settings",
                            records = settings,
                            addLabel = "Add Setting",
                            onAdd = {
                                selectedCollection = "settings"
                                showAddDialog = true
                            },
                            onDelete = {
                                deleteRecord("settings", it)
                            },
                            onStatus = {
                                updateStatus(
                                    "settings",
                                    it,
                                    if (it.status == "Active") "Inactive" else "Active"
                                )
                            }
                        )
                    }
                }

                if (message.isNotBlank()) {
                    Text(
                        message,
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = {
                Text(
                    when (selectedCollection) {
                        "products" -> "Add Product"
                        "offers" -> "Add Offer"
                        else -> "Add Setting"
                    }
                )
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = addTitle,
                        onValueChange = { addTitle = it },
                        label = { Text("Name / Title") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (selectedCollection == "products") {
                        OutlinedTextField(
                            value = addPrice,
                            onValueChange = { addPrice = it },
                            label = { Text("Price") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = addDescription,
                        onValueChange = { addDescription = it },
                        label = { Text("Description") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { saveNewRecord() }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun AdminStat(title: String, count: Int) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(17.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(
                count.toString(),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun AdminListScreen(
    title: String,
    records: List<AdminRecord>,
    addLabel: String,
    onAdd: () -> Unit,
    onDelete: (AdminRecord) -> Unit,
    onStatus: (AdminRecord) -> Unit,
    statusButton: Boolean = true,
    statusLabel: String = "Change Status"
) {
    Column(Modifier.fillMaxSize()) {
        Text(
            title,
            modifier = Modifier.padding(14.dp),
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold
        )

        Button(
            onClick = onAdd,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            Text(addLabel)
        }

        if (records.isEmpty()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text("No records found")
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(10.dp)
            ) {
                items(records, key = { it.id }) { record ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                record.title,
                                fontWeight = FontWeight.Bold
                            )
                            if (record.subtitle.isNotBlank()) {
                                Text(record.subtitle)
                            }
                            Text(
                                "Status: ${record.status}",
                                color = MaterialTheme.colorScheme.primary
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                if (statusButton) {
                                    TextButton(
                                        onClick = { onStatus(record) }
                                    ) {
                                        Text(statusLabel)
                                    }
                                }

                                TextButton(
                                    onClick = { onDelete(record) }
                                ) {
                                    Text(
                                        "Delete",
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun nextOrderStatus(current: String): String {
    return when (current) {
        "Pending" -> "Confirmed"
        "Confirmed" -> "Shipped"
        "Shipped" -> "Delivered"
        "Delivered" -> "Delivered"
        else -> "Confirmed"
    }
}
