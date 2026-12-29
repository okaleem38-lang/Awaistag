
package com.awaistag.app

import android.os.Bundle
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import coil.compose.AsyncImage
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging

private const val OWNER_EMAIL = "okaleem38@gmail.com"
private const val OWNER_UID = "Jfp0Q5VOdKRPXBMmLNE1OZNpVP03"

private val DeepGreen = Color(0xFF5B16C9)
private val FreshGreen = Color(0xFF8B35F0)
private val LightGreen = Color(0xFFF1E9FF)
private val NixeroIvory = Color(0xFF10001F)
private val NixeroLime = Color(0xFFE4C7FF)
private val NixeroMuted = Color(0xFF766A86)

data class ShopCategory(val name: String, val icon: ImageVector)

data class ShopProduct(
    val id: String,
    val name: String,
    val price: Double,
    val category: String,
    val stock: Int = 999,
    val imageUrl: String = "",
    val source: String = "",
    val sellerId: String = ""
)

data class SellerOrder(val id: String, val customerName: String, val phone: String, val address: String, val itemsSummary: String, val total: String, val status: String)

data class AdminOrder(
    val id: String,
    val customerName: String,
    val phone: String,
    val address: String,
    val total: String,
    val status: String,
    val paymentMethod: String
)

data class CustomerOrderSummary(val id: String, val total: String, val status: String, val created: String, val items: String)

data class SupportMessage(
    val id: String,
    val userId: String,
    val userEmail: String,
    val text: String,
    val sender: String,
    val createdAt: String
)

internal fun checkoutCartIssue(cart: List<ShopProduct>, catalogue: List<ShopProduct>): String? {
    if (cart.isEmpty()) return "Your cart is empty."
    val quantities = cart.groupingBy { it.id }.eachCount()
    for ((productId, quantity) in quantities) {
        if (productId.startsWith("demo-")) {
            return "Demo products cannot be ordered. Please choose a listed seller product."
        }
        val liveProduct = catalogue.firstOrNull { it.id == productId }
            ?: return "A cart product is no longer available. Remove it and add an available product again."
        if (liveProduct.stock <= 0 || quantity > liveProduct.stock) {
            return "Stock changed for ${liveProduct.name}. Please review your cart before ordering."
        }
        val cartProduct = cart.first { it.id == productId }
        if (kotlin.math.abs(liveProduct.price - cartProduct.price) > 0.009) {
            return "The price for ${liveProduct.name} has changed. Remove it and add it again to confirm the current price."
        }
        if (liveProduct.name != cartProduct.name || liveProduct.category != cartProduct.category) {
            return "Product details changed for ${liveProduct.name}. Please refresh your cart."
        }
    }
    return null
}

private fun parseNixeroCsvLine(line: String): List<String> {
    val values = mutableListOf<String>()
    val cell = StringBuilder()
    var quoted = false
    var i = 0
    while (i < line.length) {
        val ch = line[i]
        if (ch == '"') {
            if (quoted && i + 1 < line.length && line[i + 1] == '"') {
                cell.append('"')
                i++
            } else quoted = !quoted
        } else if (ch == ',' && !quoted) {
            values.add(cell.toString().trim())
            cell.setLength(0)
        } else cell.append(ch)
        i++
    }
    values.add(cell.toString().trim())
    return values
}

private fun postOrderStatusNotification(context: Context, orderId: String, status: String) {
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        manager.createNotificationChannel(NotificationChannel("nexora_orders", "Order updates", NotificationManager.IMPORTANCE_DEFAULT))
    }
    val notification = NotificationCompat.Builder(context, "nexora_orders")
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("Nexora Market order update")
        .setContentText("Order #${orderId.takeLast(6)} is now $status")
        .setAutoCancel(true)
        .build()
    try { manager.notify(orderId.hashCode(), notification) } catch (_: SecurityException) { }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel("nexora_orders", "Order updates", NotificationManager.IMPORTANCE_DEFAULT)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        setContent { NixeroApp() }
    }
}

@Composable
fun NixeroApp() {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }

    // Register this signed-in device for secure server-sent order push notifications.
    DisposableEffect(auth.currentUser?.uid) {
        val uid = auth.currentUser?.uid
        if (uid != null) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (FirebaseAuth.getInstance().currentUser?.uid == uid && token.isNotBlank()) {
                    val tokenId = java.security.MessageDigest.getInstance("SHA-256")
                        .digest(token.toByteArray())
                        .joinToString("") { "%02x".format(it) }
                    db.collection("users").document(uid).collection("fcmTokens")
                        .document(tokenId)
                        .set(hashMapOf(
                            "token" to token,
                            "platform" to "android",
                            "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                        ))
                }
            }
        }
        onDispose { }
    }

    val initialUser = auth.currentUser
    val initialOwner = initialUser?.uid == OWNER_UID
    var isOwner by remember {
        mutableStateOf(initialOwner && initialUser?.isEmailVerified == true)
    }
    var selectedCountry by remember { mutableStateOf("Pakistan") }
    var page by remember {
        mutableStateOf(
            when {
                initialOwner && initialUser?.isEmailVerified == true -> "admin"
                else -> "country"
            }
        )
    }
    var selectedCategory by remember { mutableStateOf("") }
    var products by remember { mutableStateOf(listOf<ShopProduct>()) }
    var cart by remember { mutableStateOf(listOf<ShopProduct>()) }
    var adminOrders by remember { mutableStateOf(listOf<AdminOrder>()) }
    var adminMessages by remember { mutableStateOf(listOf<SupportMessage>()) }
    var adminOperationMessage by remember { mutableStateOf("") }
    var productLoadError by remember { mutableStateOf("") }

    DisposableEffect(isOwner) {
        if (isOwner) {
            val messageRegistration = db.collection("messages")
                .addSnapshotListener { snapshot, error ->
                    if (error == null && snapshot != null) {
                        adminMessages = snapshot.documents.map { doc ->
                            SupportMessage(
                                id = doc.id,
                                userId = doc.getString("userId") ?: "",
                                userEmail = doc.getString("userEmail") ?: "",
                                text = doc.getString("text") ?: "",
                                sender = doc.getString("sender") ?: "customer",
                                createdAt = doc.getTimestamp("createdAt")?.toDate()?.toString() ?: ""
                            )
                        }.sortedBy { it.createdAt }
                    }
                }
            val registration = db.collection("orders")
                .addSnapshotListener { snapshot, error ->
                    if (error == null && snapshot != null) {
                        adminOrders = snapshot.documents.map { doc ->
                            AdminOrder(
                                id = doc.id,
                                customerName = doc.getString("customerName") ?: "Customer",
                                phone = doc.getString("phone") ?: "",
                                address = doc.getString("address") ?: "",
                                total = doc.get("total")?.toString() ?: "0",
                                status = doc.getString("status") ?: "Pending",
                                paymentMethod = doc.getString("paymentMethod") ?: "COD"
                            )
                        }
                    }
                }
            onDispose {
                registration.remove()
                messageRegistration.remove()
            }
        } else {
            adminOrders = emptyList()
            adminMessages = emptyList()
            onDispose { }
        }
    }

    // Firebase se products automatically load karein
    DisposableEffect(Unit) {
        val registration = db.collection("products")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    productLoadError = "Unable to load products: ${error.localizedMessage ?: "Please try again later."}"
                } else if (snapshot != null) {
                    productLoadError = ""
                    products = snapshot.documents.mapNotNull { document ->
                        val name = document.getString("name") ?: return@mapNotNull null
                        val category = document.getString("category") ?: ""
                        val priceValue = document.get("price")
                        val price = when (priceValue) {
                            is Number -> priceValue.toDouble()
                            is String -> priceValue.toDoubleOrNull() ?: return@mapNotNull null
                            else -> return@mapNotNull null
                        }
                        // Ignore malformed Firestore products so invalid prices cannot enter cart totals.
                        if (!price.isFinite() || price <= 0.0) return@mapNotNull null

                        ShopProduct(
                            id = document.id,
                            name = name,
                            price = price,
                            category = category,
                            stock = (document.getLong("stock") ?: 0L).coerceAtLeast(0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                            imageUrl = document.getString("imageUrl") ?: "",
                            source = document.getString("source") ?: "",
                            sellerId = document.getString("sellerId") ?: ""
                        )
                    }
                }
            }

        onDispose { registration.remove() }
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = DeepGreen,
            secondary = FreshGreen
        )
    ) {
        when (page) {
            "country" -> CountrySelectionScreen(
                selectedCountry = selectedCountry,
                onSelectCountry = { country -> selectedCountry = country },
                onContinue = {
                    val currency = mapOf("Pakistan" to "PKR", "United States" to "USD", "United Kingdom" to "GBP", "United Arab Emirates" to "AED", "Saudi Arabia" to "SAR", "India" to "INR")[selectedCountry] ?: "PKR"
                    auth.currentUser?.let { user ->
                        db.collection("customerSettings").document(user.uid).set(
                            hashMapOf("country" to selectedCountry, "currency" to currency),
                            com.google.firebase.firestore.SetOptions.merge()
                        )
                    }
                    page = if (auth.currentUser != null) "home" else "welcome"
                }
            )

            "welcome" -> WelcomeScreen(
                onSignup = { page = "signup" },
                onLogin = { page = "login" },
                onAdmin = { page = "adminLogin" }
            )

            "signup", "login", "adminLogin" -> AccountScreen(
                title = when (page) {
                    "signup" -> "Create Your Account"
                    "adminLogin" -> "Owner Admin Login"
                    else -> "Welcome Back"
                },
                buttonText = if (page == "signup") "Sign Up" else "Login",
                onBack = { page = "welcome" },
                onSuccess = {
                    val signedInUser = auth.currentUser
                    if (signedInUser?.uid == OWNER_UID && signedInUser.isEmailVerified) {
                        isOwner = true
                        page = "admin"
                    } else if (signedInUser?.uid == OWNER_UID) {
                        isOwner = false
                        auth.signOut()
                        page = "welcome"
                    } else if (page != "adminLogin") {
                        isOwner = false
                        val currency = mapOf("Pakistan" to "PKR", "United States" to "USD", "United Kingdom" to "GBP", "France" to "EUR", "Germany" to "EUR", "India" to "INR", "Nepal" to "NPR")[selectedCountry] ?: "PKR"
                        signedInUser?.let { user ->
                            db.collection("customerSettings").document(user.uid).set(
                                hashMapOf("country" to selectedCountry, "currency" to currency),
                                com.google.firebase.firestore.SetOptions.merge()
                            )
                        }
                        page = "home"
                    } else {
                        auth.signOut()
                        page = "welcome"
                    }
                }
            )

            "admin" -> if (isOwner) {
                OwnerDashboard(
                    products = products,
                    orders = adminOrders,
                    messages = adminMessages,
                    operationMessage = adminOperationMessage,
                    onReplyMessage = { userId, userEmail, reply ->
                        db.collection("messages").add(hashMapOf(
                            "userId" to userId,
                            "userEmail" to userEmail,
                            "text" to reply,
                            "sender" to "support",
                            "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                        )).addOnSuccessListener {
                            adminOperationMessage = "Support reply sent."
                        }.addOnFailureListener { error ->
                            adminOperationMessage = "Reply failed: ${error.localizedMessage ?: "Firebase error"}"
                        }
                    },
                    onUpdateOrder = { order, status ->
                        db.collection("orders").document(order.id)
                            .update("status", status)
                            .addOnSuccessListener { adminOperationMessage = "Order status updated to $status." }
                            .addOnFailureListener { error -> adminOperationMessage = "Order update failed: ${error.localizedMessage ?: "Firebase error"}" }
                    },
                    onAdd = { name, price, category, stock, isDaraz ->
                        val commission = if (isDaraz) price * 0.02 else 0.0
                        val data = hashMapOf(
                            "name" to name,
                            "price" to (price + commission).toString(),
                            "basePrice" to price,
                            "source" to if (isDaraz) "Daraz (manual import)" else "Nixero",
                            "commissionRate" to if (isDaraz) 2 else 0,
                            "commissionAmount" to commission,
                            "category" to category,
                            "stock" to stock
                        )
                        db.collection("products").add(data)
                            .addOnSuccessListener { adminOperationMessage = "Product added successfully." }
                            .addOnFailureListener { error -> adminOperationMessage = "Product add failed: ${error.localizedMessage ?: "Firebase error"}" }
                    },
                    onUpdateStock = { product, stock ->
                        db.collection("products").document(product.id)
                            .update("stock", stock)
                            .addOnSuccessListener { adminOperationMessage = "Stock updated for ${product.name}." }
                            .addOnFailureListener { error -> adminOperationMessage = "Stock update failed: ${error.localizedMessage ?: "Firebase error"}" }
                    },
                    onDelete = { product ->
                        db.collection("products")
                            .document(product.id)
                            .delete()
                            .addOnSuccessListener { adminOperationMessage = "Product deleted." }
                            .addOnFailureListener { error -> adminOperationMessage = "Product delete failed: ${error.localizedMessage ?: "Firebase error"}" }
                    },
                    onLogout = {
                        auth.signOut()
                        isOwner = false
                        page = "welcome"
                    }
                )
            } else {
                page = "welcome"
            }

            else -> ShoppingHome(
                page = page,
                initialCountry = selectedCountry,
                products = products,
                productLoadError = productLoadError,
                cart = cart,
                selectedCategory = selectedCategory,
                onCategory = {
                    selectedCategory = it
                    page = "Categories"
                },
                onTab = { destination ->
                    page = if (destination == "login") "login" else destination
                },
                onAddCart = { product ->
                    val latest = products.firstOrNull { it.id == product.id }
                    when {
                        latest == null -> adminOperationMessage = "This product is no longer available."
                        latest.stock <= cart.count { it.id == product.id } -> adminOperationMessage = "Is product ka available stock khatam hai."
                        else -> cart = cart + latest
                    }
                },
                onRemoveCart = { product -> cart = cart.toMutableList().also { it.remove(product) } },
                onClearCart = { cart = emptyList() },
                onProductViewed = { product ->
                    val user = auth.currentUser
                    if (user != null) {
                        val viewed = hashMapOf<String, Any>(
                            "id" to product.id,
                            "name" to product.name,
                            "price" to product.price,
                            "category" to product.category,
                            "viewedAt" to System.currentTimeMillis()
                        )
                        db.collection("customerSettings").document(user.uid)
                            .update("recentlyViewed", com.google.firebase.firestore.FieldValue.arrayUnion(viewed))
                            .addOnFailureListener {
                                db.collection("customerSettings").document(user.uid)
                                    .set(hashMapOf("recentlyViewed" to listOf(viewed)), com.google.firebase.firestore.SetOptions.merge())
                            }
                    }
                },
                onLogout = {
                    auth.signOut()
                    cart = emptyList()
                    page = "welcome"
                }
            )
        }
    }
}

@Composable
fun CountrySelectionScreen(
    selectedCountry: String,
    onSelectCountry: (String) -> Unit,
    onContinue: () -> Unit
) {
    val countries = listOf(
        Triple("🇵🇰", "Pakistan", "PKR"),
        Triple("🇺🇸", "United States", "USD"),
        Triple("🇬🇧", "United Kingdom", "GBP"),
        Triple("🇦🇪", "United Arab Emirates", "AED"),
        Triple("🇸🇦", "Saudi Arabia", "SAR"),
        Triple("🇮🇳", "India", "INR")
    )
    Column(
        Modifier.fillMaxSize().background(Color(0xFF16002F)).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.fillMaxWidth().background(
                androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF41008C), Color(0xFF17002F))),
                RoundedCornerShape(26.dp)
            ).padding(vertical = 22.dp, horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(62.dp).background(Color(0xFF8500F5), RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
                    Text("NM", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Black, letterSpacing = (-2).sp)
                }
                Text("NEXORA", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("MARKET", color = Color(0xFFE64BFF), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp)
                Text("Shop Smart • Live Better", color = Color.White, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8F0FF)),
            border = androidx.compose.foundation.BorderStroke(2.dp, Color(0xFF9D43FF))
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🌐", fontSize = 34.sp)
                Text("Your Country", color = Color(0xFF260052), fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                Text("Select your country to continue", color = Color(0xFF654080), fontSize = 13.sp)
                Spacer(Modifier.height(16.dp))
                countries.chunked(3).forEach { rowCountries ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowCountries.forEach { (flag, country, currency) ->
                            val selected = selectedCountry == country
                            Card(
                                Modifier.weight(1f).height(112.dp).clickable { onSelectCountry(country) },
                                shape = RoundedCornerShape(17.dp),
                                colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFFE9D5FF) else Color.White),
                                border = androidx.compose.foundation.BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Color(0xFF8500F5) else Color(0xFFD7B8F5))
                            ) {
                                Column(Modifier.fillMaxSize().padding(7.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    Text(flag, fontSize = 30.sp)
                                    Text(country, color = Color(0xFF260052), fontSize = if (country == "Saudi Arabia") 10.sp else 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(currency, color = Color(0xFF7600D9), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    if (selected) Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = Color(0xFF8500F5), modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                }
                Spacer(Modifier.height(7.dp))
                Button(
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7900E8))
                ) {
                    Text("Continue  ❯", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = Color(0xFF7200D4), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("Your information is safe with us", color = Color(0xFF3D1768), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
@Composable
fun WelcomeScreen(
    onSignup: () -> Unit,
    onLogin: () -> Unit,
    onAdmin: () -> Unit
) {
    Box(Modifier.fillMaxSize().background(NixeroIvory).padding(22.dp), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).background(NixeroLime, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.ShoppingBag, null, tint = DeepGreen, modifier = Modifier.size(27.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("NEXORA", color = DeepGreen, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Text("SHOP SMART • LIVE BETTER", color = NixeroMuted, fontSize = 9.sp, letterSpacing = 1.5.sp)
                }
            }
            Spacer(Modifier.height(18.dp))
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(30.dp), colors = CardDefaults.cardColors(containerColor = DeepGreen)) {
                Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("WELCOME TO NIXERO", color = NixeroLime, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                    Text("Discover more.\nShop better.", color = Color.White, fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Your style. Your picks. Your marketplace.", color = Color(0xFFF1E9FF), fontSize = 14.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, null, tint = NixeroLime)
                        Spacer(Modifier.width(8.dp))
                        Text("Everything you love, in one place", color = Color.White, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Button(onClick = onSignup, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = DeepGreen, contentColor = Color.White)) {
                Text("Create account", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = onLogin, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = DeepGreen)) {
                Text("Login", fontWeight = FontWeight.SemiBold)
            }
            TextButton(onClick = onAdmin, modifier = Modifier.fillMaxWidth()) { Text("Owner admin", color = NixeroMuted, fontSize = 12.sp) }
        }
    }
}

@Composable
fun AccountScreen(
    title: String,
    buttonText: String,
    onBack: () -> Unit,
    onSuccess: () -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(if (title == "Owner Admin Login") OWNER_EMAIL else "") }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var verificationPending by remember { mutableStateOf(false) }
    var moreOptionsExpanded by remember { mutableStateOf(false) }

    val auth = remember { FirebaseAuth.getInstance() }
    val context = LocalContext.current
    val activity = context as? Activity
    val googleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            try {
                val account = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                    .getResult(com.google.android.gms.common.api.ApiException::class.java)
                val idToken = account.idToken
                if (idToken.isNullOrBlank()) {
                    message = "Google ID token nahi mila. Firebase Google provider aur Web Client ID configure karein."
                } else {
                    loading = true
                    val credential = com.google.firebase.auth.GoogleAuthProvider.getCredential(idToken, null)
                    auth.signInWithCredential(credential).addOnCompleteListener { signIn ->
                        loading = false
                        if (signIn.isSuccessful && auth.currentUser?.uid != OWNER_UID) {
                            onSuccess()
                        } else if (signIn.isSuccessful) {
                            auth.signOut()
                            message = "Owner account ke liye Owner Admin Login use karein."
                        } else {
                            message = "Google login failed: ${signIn.exception?.localizedMessage ?: "Firebase error"}"
                        }
                    }
                }
            } catch (error: Exception) {
                message = "Google sign-in fail hua: ${error.localizedMessage ?: "Please try again"}"
            }
        } else {
            message = "Google sign-in cancel hua."
        }
    }

    val isSignup = buttonText == "Sign Up"
    Column(
        Modifier.fillMaxSize().background(Color(0xFF16052E)).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(66.dp).background(Color(0xFF7026D9), RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
            Text("NM", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(10.dp))
        Text("NEXORA MARKET", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
        Text(if (isSignup) "Create an account and start exploring" else if (title == "Owner Admin Login") "Secure access to your store dashboard" else "Sign in and pick up where you left off", color = Color(0xFFCBB4EE), fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFCFF))) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                Text(title, fontSize = 25.sp, fontWeight = FontWeight.Bold, color = Color(0xFF35105D))
                Text(if (isSignup) "Join NEXORA MARKET today" else if (title == "Owner Admin Login") "Authorized administrator access" else "Your marketplace is just a sign-in away", color = Color(0xFF766A86), fontSize = 13.sp)
                if (isSignup) OutlinedTextField(value = fullName, onValueChange = { fullName = it.take(80) }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text(if (title == "Owner Admin Login") "Owner Email Address" else "Email Address") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true)
                OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text(if (isSignup) "Create Password" else "Password") }, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation(), singleLine = true)
                Button(
                    onClick = {
                        if ((isSignup && fullName.trim().length !in 2..80) || email.isBlank() || password.length < 6) {
                            message = if (isSignup && fullName.trim().length !in 2..80) "Please enter your full name (2–80 characters)." else "Valid email aur 6 characters ka password enter karein."
                        } else if (title == "Owner Admin Login" && !email.trim().equals(OWNER_EMAIL, ignoreCase = true)) {
                            message = "Owner Admin ke liye configured owner email use karein."
                        } else {
                            loading = true
                            val task = if (isSignup) auth.createUserWithEmailAndPassword(email.trim(), password) else auth.signInWithEmailAndPassword(email.trim(), password)
                            task.addOnCompleteListener { result ->
                                loading = false
                                if (result.isSuccessful) {
                                    val currentUser = auth.currentUser
                                    val ownerAccount = currentUser?.uid == OWNER_UID
                                    if (isSignup) {
                                        if (ownerAccount) { message = "Owner account pehle se configured hai."; auth.signOut() }
                                        else {
                                            currentUser?.let { user ->
                                                user.updateProfile(com.google.firebase.auth.UserProfileChangeRequest.Builder().setDisplayName(fullName.trim()).build())
                                                FirebaseFirestore.getInstance().collection("users").document(user.uid).set(hashMapOf("fullName" to fullName.trim(), "email" to email.trim()), com.google.firebase.firestore.SetOptions.merge())
                                            }
                                            onSuccess()
                                        }
                                    } else if (title == "Owner Admin Login" && !ownerAccount) {
                                        auth.signOut(); message = "Owner Admin ke liye authorized owner account zaroori hai."
                                    } else if (ownerAccount && currentUser?.isEmailVerified != true) {
                                        verificationPending = true
                                        currentUser?.sendEmailVerification()?.addOnCompleteListener { verification ->
                                            message = if (verification.isSuccessful) "Verification email bhej di gayi hai. Inbox/Spam check karein, link open karein, phir neeche 'I've verified' dabayein." else "Email send nahi hui: ${verification.exception?.localizedMessage ?: "Firebase error"}."
                                        }
                                    } else onSuccess()
                                } else {
                                    val authError = result.exception as? com.google.firebase.auth.FirebaseAuthException
                                    message = if (authError != null) "Firebase error ${authError.errorCode}: ${authError.localizedMessage ?: "Login failed"}" else result.exception?.localizedMessage ?: "Login failed"
                                }
                            }
                        }
                    },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7026D9))
                ) { Text(if (loading) "Please wait..." else buttonText, fontWeight = FontWeight.Bold) }
                if (title == "Welcome Back" && !verificationPending) {
                    TextButton(
                        onClick = {
                            if (email.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
                                message = "Password reset ke liye pehle valid email address enter karein."
                            } else {
                                loading = true
                                auth.sendPasswordResetEmail(email.trim()).addOnCompleteListener { reset ->
                                    loading = false
                                    message = if (reset.isSuccessful) {
                                        "Password reset email bhej di gayi hai. Inbox aur Spam check karein."
                                    } else {
                                        "Password reset nahi hui: " + (reset.exception?.localizedMessage ?: "Firebase error")
                                    }
                                }
                            }
                        },
                        enabled = !loading,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Forgot Password?", color = Color(0xFF7026D9), fontWeight = FontWeight.SemiBold)
                    }
                }
                if (title != "Owner Admin Login" && !verificationPending) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        HorizontalDivider(Modifier.weight(1f), color = Color(0xFFE5D9F1))
                        Text("  OR  ", color = Color(0xFF8C7B9C), fontSize = 11.sp)
                        HorizontalDivider(Modifier.weight(1f), color = Color(0xFFE5D9F1))
                    }
                    OutlinedButton(onClick = {
                        val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
                        if (activity == null) message = "Google sign-in is unavailable on this screen."
                        else if (id == 0) message = "Google setup pending: Firebase Console mein Google provider enable karke updated google-services.json add karein."
                        else {
                            val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).requestEmail().requestIdToken(context.getString(id)).build()
                            googleLauncher.launch(GoogleSignIn.getClient(activity, options).signInIntent)
                        }
                    }, modifier = Modifier.fillMaxWidth(), enabled = !loading, shape = RoundedCornerShape(12.dp)) { Text("G   Continue with Google") }
                    OutlinedButton(onClick = { message = "Facebook sign-in abhi configure nahi hai. Email/password se account bana sakte hain." }, modifier = Modifier.fillMaxWidth(), enabled = !loading, shape = RoundedCornerShape(12.dp)) { Text("f   Continue with Facebook") }
                    OutlinedButton(onClick = { message = "Apple sign-in abhi configure nahi hai. Email/password se account bana sakte hain." }, modifier = Modifier.fillMaxWidth(), enabled = !loading, shape = RoundedCornerShape(12.dp)) { Text("Apple   Continue with Apple") }
                }
                if (title == "Welcome Back" && !verificationPending) TextButton(onClick = { moreOptionsExpanded = !moreOptionsExpanded }, modifier = Modifier.fillMaxWidth(), enabled = !loading) { Text(if (moreOptionsExpanded) "Hide more options" else "More options") }
                if (isSignup) TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Already have an account? Login") }
                else TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
                Text(message, color = if (message.contains("bhej di") || message.contains("Verification email")) DeepGreen else Color.Red, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Shop Smart  •  Live Better", color = Color(0xFFCBB4EE), fontSize = 12.sp)
    }

}

private fun categoryImageUrl(name: String): String = when (name) {
    "Tech & Gadgets", "Mobiles", "Electronics", "Smart Watches" -> "https://images.unsplash.com/photo-1498049794561-7780e7231661?w=900"
    "Laptops" -> "https://images.unsplash.com/photo-1496181133206-80ce9b88a853?w=900"
    "Fashion Studio", "Fashion", "Footwear", "Shoes", "Bags" -> "https://images.unsplash.com/photo-1483985988355-763728e1935b?w=900"
    "Home & Decor", "Home & Living" -> "https://images.unsplash.com/photo-1600210492486-724fe5c67fb0?w=900"
    "Beauty & Care", "Beauty & Personal Care" -> "https://images.unsplash.com/photo-1608248543803-ba4f8c70ae0b?w=900"
    "Daily Essentials" -> "https://images.unsplash.com/photo-1543163521-1bf539c55dd2?w=900"
    "Sports & Fitness", "Sports" -> "https://images.unsplash.com/photo-1517836357463-d25dfeac3438?w=900"
    "Toys & Games", "Gaming" -> "https://images.unsplash.com/photo-1558877385-81a1d6f9c7f4?w=900"
    "Books & Stationery" -> "https://images.unsplash.com/photo-1507842217343-583bb7270b66?w=900"
    "Auto Accessories" -> "https://images.unsplash.com/photo-1492144534655-ae79c964c9d7?w=900"
    "Kids & Baby" -> "https://images.unsplash.com/photo-1516627145497-ae6968895b74?w=900"
    else -> "https://images.unsplash.com/photo-1498049794561-7780e7231661?w=900"
}

@Composable
fun ShoppingHome(
    page: String,
    initialCountry: String,
    products: List<ShopProduct>,
    productLoadError: String,
    cart: List<ShopProduct>,
    selectedCategory: String,
    onCategory: (String) -> Unit,
    onTab: (String) -> Unit,
    onAddCart: (ShopProduct) -> Unit,
    onRemoveCart: (ShopProduct) -> Unit,
    onClearCart: () -> Unit,
    onProductViewed: (ShopProduct) -> Unit,
    onLogout: () -> Unit
) {
    val categories = listOf(
        ShopCategory("Tech & Gadgets", Icons.Default.PhoneAndroid),
        ShopCategory("Fashion Studio", Icons.Default.Checkroom),
        ShopCategory("Home & Decor", Icons.Default.Home),
        ShopCategory("Beauty & Care", Icons.Default.Face),
        ShopCategory("Daily Essentials", Icons.Default.ShoppingBasket),
        ShopCategory("Sports & Fitness", Icons.Default.FitnessCenter),
        ShopCategory("Toys & Games", Icons.Default.Toys),
        ShopCategory("Books & Stationery", Icons.Default.MenuBook),
        ShopCategory("Auto Accessories", Icons.Default.DirectionsCar),
        ShopCategory("Kids & Baby", Icons.Default.ChildCare)
    )

    val displayProducts = products
    val sampleCategories = listOf("Tech & Gadgets", "Fashion Studio", "Home & Decor", "Beauty & Care", "Daily Essentials", "Sports & Fitness", "Toys & Games", "Books & Stationery", "Auto Accessories", "Kids & Baby")
    val sampleNames = listOf("Smartphone • Sample", "Wireless Earbuds", "Smart Watch", "Phone Stand", "USB-C Cable", "Power Bank", "Everyday Backpack", "Casual T-Shirt", "Storage Organizer", "Desk Lamp", "Water Bottle", "Face Cleanser", "Hair Brush", "Yoga Mat", "Notebook Set", "Toy Building Blocks", "Car Phone Holder", "Lunch Box", "Running Cap", "LED Night Light", "Travel Pouch", "Bluetooth Speaker", "Kitchen Container", "Sunglasses", "Sports Bottle", "Pencil Case")
    val sampleImageUrls = listOf(
        "https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?w=900",
        "https://images.unsplash.com/photo-1503602642458-232111445657?w=900",
        "https://images.unsplash.com/photo-1505740420928-5e560c06d30e?w=900",
        "https://images.unsplash.com/photo-1523275335684-37898b6baf30?w=900",
        "https://images.unsplash.com/photo-1583394838336-acd977736f90?w=900",
        "https://images.unsplash.com/photo-1602143407151-7111542de6e8?w=900",
        "https://images.unsplash.com/photo-1553062407-98eeb64c6a62?w=900",
        "https://images.unsplash.com/photo-1521572163474-6864f9cf17ab?w=900",
        "https://images.unsplash.com/photo-1542291026-7eec264c27ff?w=900",
        "https://images.unsplash.com/photo-1507473885765-e6ed057f782c?w=900",
        "https://images.unsplash.com/photo-1556229010-6c3f2c9ca5f8?w=900",
        "https://images.unsplash.com/photo-1522335789203-aabd1fc54bc9?w=900",
        "https://images.unsplash.com/photo-1544367567-0f2fcb009e0b?w=900",
        "https://images.unsplash.com/photo-1507842217343-583bb7270b66?w=900",
        "https://images.unsplash.com/photo-1558877385-81a1d6f9c7f4?w=900",
        "https://images.unsplash.com/photo-1600210492486-724fe5c67fb0?w=900",
        "https://images.unsplash.com/photo-1517836357463-d25dfeac3438?w=900",
        "https://images.unsplash.com/photo-1544816155-12df9643f363?w=900",
        "https://images.unsplash.com/photo-1556911220-bff31c812dba?w=900",
        "https://images.unsplash.com/photo-1530549387789-4c1017266635?w=900",
        "https://images.unsplash.com/photo-1608043152269-423dbba4e7e1?w=900",
        "https://images.unsplash.com/photo-1492144534655-ae79c964c9d7?w=900",
        "https://images.unsplash.com/photo-1516627145497-ae6968895b74?w=900",
        "https://images.unsplash.com/photo-1496181133206-80ce9b88a853?w=900",
        "https://images.unsplash.com/photo-1483985988355-763728e1935b?w=900",
        "https://images.unsplash.com/photo-1608248543803-ba4f8c70ae0b?w=900"
    )
    val homeSamples = remember {
        (1..250).map { index ->
            ShopProduct(
                "demo-home-$index",
                sampleNames[(index - 1) % sampleNames.size] + " • Sample $index",
                0.0,
                sampleCategories[(index - 1) % sampleCategories.size],
                0,
                sampleImageUrls[(index - 1) % sampleImageUrls.size]
            )
        }
    }

    var selectedCountry by remember { mutableStateOf(initialCountry) }
    var countryMenuExpanded by remember { mutableStateOf(false) }
    val supportedCountries = listOf("Pakistan", "United States", "United Kingdom", "France", "Germany", "India", "Nepal")
    val countryCurrency = mapOf("Pakistan" to "PKR", "United States" to "USD", "United Kingdom" to "GBP", "France" to "EUR", "Germany" to "EUR", "India" to "INR", "Nepal" to "NPR")
    val signedInForCountry = FirebaseAuth.getInstance().currentUser
    LaunchedEffect(signedInForCountry?.uid) {
        if (signedInForCountry != null) {
            FirebaseFirestore.getInstance().collection("customerSettings").document(signedInForCountry.uid).get()
                .addOnSuccessListener { doc ->
                    val saved = doc.getString("country")
                    if (saved in supportedCountries) selectedCountry = saved ?: "Pakistan"
                }
        }
    }
    var search by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf("Recommended") }
    var sortExpanded by remember { mutableStateOf(false) }
    var availabilityFilter by remember { mutableStateOf("All") }
    var selectedProduct by remember { mutableStateOf<ShopProduct?>(null) }
    
    var wishlistFeedback by remember { mutableStateOf("") }
    var checkoutName by remember { mutableStateOf("") }
    var checkoutPhone by remember { mutableStateOf("") }
    var checkoutAddress by remember { mutableStateOf("") }
    var selectedPaymentMethod by remember { mutableStateOf("Cash on Delivery") }
    var selectedDeliveryMethod by remember { mutableStateOf("Standard Delivery") }
    var checkoutMessage by remember { mutableStateOf("") }
    var placingOrder by remember { mutableStateOf(false) }
    var checkoutOrderId by remember { mutableStateOf(java.util.UUID.randomUUID().toString()) }
    var orderSummaries by remember { mutableStateOf(listOf<CustomerOrderSummary>()) }
    var knownOrderStatuses by remember { mutableStateOf(mapOf<String, String>()) }
    var reviewedOrderIds by remember { mutableStateOf(setOf<String>()) }
    var reviewRatings by remember { mutableStateOf(mapOf<String, Int>()) }
    var reviewDrafts by remember { mutableStateOf(mapOf<String, String>()) }
    var reviewSubmittingIds by remember { mutableStateOf(setOf<String>()) }
    val localContext = LocalContext.current
    var orderLoadMessage by remember { mutableStateOf("") }
    var loadingOrders by remember { mutableStateOf(false) }
    val firebaseAuth = remember { FirebaseAuth.getInstance() }
    val firestore = remember { FirebaseFirestore.getInstance() }
    val signedInUser = firebaseAuth.currentUser

    // Checkout par hi saved customer details load karein; user ke typed values overwrite na hon.
    LaunchedEffect(page, signedInUser?.uid) {
        val user = signedInUser
        if (page == "Cart" && user != null) {
            firestore.collection("customers").document(user.uid).get()
                .addOnSuccessListener { doc ->
                    if (checkoutName.isBlank()) checkoutName = doc.getString("name") ?: user.displayName ?: ""
                    if (checkoutPhone.isBlank()) checkoutPhone = doc.getString("phone") ?: ""
                    if (checkoutAddress.isBlank()) checkoutAddress = doc.getString("address") ?: ""
                }
        }
    }

    DisposableEffect(page, signedInUser?.uid) {
        val uid = signedInUser?.uid
        if (uid != null) {
            loadingOrders = true
            orderSummaries = emptyList()
            orderLoadMessage = ""
            val registration = firestore.collection("orders")
                .whereEqualTo("userId", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        loadingOrders = false
                        orderLoadMessage = "Orders load nahi huay. Firebase rules aur internet connection check karein."
                    } else if (snapshot != null) {
                        loadingOrders = false
                        orderLoadMessage = ""
                        val docs = snapshot.documents
                        docs.forEach { doc ->
                            val newStatus = doc.getString("status") ?: "Pending"
                            val oldStatus = knownOrderStatuses[doc.id]
                            if (oldStatus != null && oldStatus != newStatus) postOrderStatusNotification(localContext, doc.id, newStatus)
                        }
                        knownOrderStatuses = docs.associate { it.id to (it.getString("status") ?: "Pending") }
                        orderSummaries = docs.sortedByDescending { it.getTimestamp("createdAt")?.toDate()?.time ?: 0L }.map { doc ->
                            val itemNames = (doc.get("items") as? List<*>)?.mapNotNull { item ->
                                (item as? Map<*, *>)?.get("name") as? String
                            }?.joinToString(", ").orEmpty()
                            CustomerOrderSummary(doc.id, doc.get("total")?.toString() ?: "0", doc.getString("status") ?: "Pending",
                                doc.getTimestamp("createdAt")?.toDate()?.toString() ?: "Recently", itemNames)
                        }
                    }
                }
            val reviewsRegistration = firestore.collection("reviews")
                .whereEqualTo("userId", uid)
                .addSnapshotListener { reviewSnapshot, reviewError ->
                    if (reviewError == null && reviewSnapshot != null) {
                        reviewedOrderIds = reviewSnapshot.documents.mapNotNull { it.getString("orderId") }.toSet()
                    }
                }
            onDispose {
                registration.remove()
                reviewsRegistration.remove()
            }
        } else {
            loadingOrders = false
            orderSummaries = emptyList()
            orderLoadMessage = ""
            onDispose { }
        }
    }

    Scaffold(
        containerColor = NixeroIvory,
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF19002F), contentColor = Color.White) {
                listOf(
                    "Home" to Icons.Default.Home,
                    "Messages" to Icons.Default.Chat,
                    "DM" to Icons.Default.Storefront,
                    "Cart" to Icons.Default.ShoppingCart,
                    "Account" to Icons.Default.Person
                ).forEach { (name, icon) ->
                    NavigationBarItem(
                        selected = page == name || (name == "DM" && page == "Mall"),
                        onClick = { onTab(if (name == "DM") "Mall" else name) },
                        icon = {
                            if (name == "DM") {
                                Surface(modifier = Modifier.size(42.dp), shape = RoundedCornerShape(13.dp), color = Color(0xFF7136C8)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("N", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
                                    }
                                }
                            } else {
                                Icon(icon, name)
                            }
                        },
                        label = { Text(name) }
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).then(if (page == "Home" || page == "Categories") Modifier.verticalScroll(rememberScrollState()) else Modifier)) {
            Row(
                Modifier.fillMaxWidth()
                    .background(Color(0xFF19002F))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(38.dp).clickable { onTab("Home") },
                    shape = RoundedCornerShape(12.dp),
                    color = NixeroLime
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("N", color = DeepGreen, fontSize = 23.sp, fontWeight = FontWeight.Black)
                    }
                }
                Column(
                    modifier = Modifier.weight(1f).clickable { onTab("Home") },
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("NEXORA", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                    Text("MARKET • SHOP SMART", color = Color(0xFFE3D4FF), fontSize = 8.sp, letterSpacing = 1.sp)
                }
                IconButton(onClick = { onTab("Wishlist") }) {
                    Icon(Icons.Default.FavoriteBorder, "Wishlist", tint = Color.White)
                }
                IconButton(onClick = { onTab("Cart") }) {
                    Icon(Icons.Default.ShoppingBag, "Cart", tint = Color.White)
                }
            }

            if (productLoadError.isNotBlank()) {
                Text(productLoadError, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), color = Color.Red, fontSize = 12.sp)
            }

            if (wishlistFeedback.isNotBlank()) {
                Text(
                    wishlistFeedback,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    color = DeepGreen,
                    fontSize = 12.sp
                )
            }

            if (page == "Home") {
                Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("SHOPPING COUNTRY", color = DeepGreen, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        Box {
                            OutlinedButton(onClick = { countryMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(selectedCountry + " • " + (countryCurrency[selectedCountry] ?: "PKR"))
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Default.ArrowDropDown, null)
                            }
                            DropdownMenu(expanded = countryMenuExpanded, onDismissRequest = { countryMenuExpanded = false }) {
                                supportedCountries.forEach { country ->
                                    DropdownMenuItem(text = { Text(country + " (" + countryCurrency[country] + ")") }, onClick = {
                                        selectedCountry = country
                                        countryMenuExpanded = false
                                        val user = FirebaseAuth.getInstance().currentUser
                                        if (user != null) FirebaseFirestore.getInstance().collection("customerSettings").document(user.uid)
                                            .set(hashMapOf("country" to country, "currency" to (countryCurrency[country] ?: "PKR")), com.google.firebase.firestore.SetOptions.merge())
                                    })
                                }
                            }
                        }
                        Text(if (selectedCountry == "Pakistan") "Pakistan COD checkout enabled." else "International country selected. Orders and delivery are not enabled here yet.", color = if (selectedCountry == "Pakistan") FreshGreen else Color(0xFF9A5A00), fontSize = 11.sp)
                    }
                }
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 12.dp, vertical = 3.dp),
                    placeholder = { Text("Search products and more", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = DeepGreen) },
                    trailingIcon = {
                        if (search.isNotBlank()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Default.Close, "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large
                )
            }

            if (page == "Home") {
                Row(
                    Modifier.fillMaxWidth().background(DeepGreen).padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("✓ Safe ordering", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("•", color = Color.White)
                    Text("Fast updates", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("•", color = Color.White)
                    Text("Customer support", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = DeepGreen)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("NEXORA MARKET", color = Color(0xFFE040FF), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
                            Text("Discover Your\nNext Favourite.", color = Color.White, fontSize = 25.sp, lineHeight = 29.sp, fontWeight = FontWeight.ExtraBold)
                            Text("250 photo samples across popular categories", color = Color(0xFFE3D4FF), fontSize = 11.sp)
                            Spacer(Modifier.height(5.dp))
                            Text("Preview catalogue • Sample items only", color = NixeroLime, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = { onTab("Categories") },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE040FF), contentColor = Color.White),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("Explore") }
                    }
                }
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 3.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("SHOP BY CATEGORY", color = DeepGreen, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                            TextButton(onClick = { onTab("Categories") }) { Text("All categories") }
                        }
                        categories.chunked(5).forEach { categoryRow ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                categoryRow.forEach { category ->
                                    Card(
                                        Modifier.weight(1f).clickable { onCategory(category.name) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF260044)),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF8B2BC2))
                                    ) {
                                        Column(Modifier.fillMaxWidth().padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            AsyncImage(model = categoryImageUrl(category.name), contentDescription = category.name, modifier = Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(8.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                                            Text(category.name.substringBefore(" "), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        }
                                    }
                                }
                                repeat(5 - categoryRow.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 3.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("COLLECT & SAVE", color = DeepGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Discover active offers and vouchers", color = NixeroMuted, fontSize = 11.sp)
                        }
                        TextButton(onClick = { onTab("Vouchers") }) { Text("View offers", color = Color(0xFFE65B25)) }
                    }
                }
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("POPULAR BRANDS", color = DeepGreen, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                                Text("Brand inspiration • Nixero is not affiliated with these brands", color = NixeroMuted, fontSize = 10.sp)
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    listOf("SAMSUNG", "APPLE", "NIKE", "ADIDAS", "SONY", "PUMA", "HP", "LENOVO").forEachIndexed { index, brand ->
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(70.dp).padding(vertical = 7.dp)) {
                                            Box(Modifier.size(54.dp).background(listOf(Color(0xFFE8EAF6), Color(0xFFF1F1F1), Color(0xFFE8F5E9), Color(0xFFFFF3E0))[index % 4], RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                                                Text(brand.take(1), color = DeepGreen, fontSize = 26.sp, fontWeight = FontWeight.Black)
                                            }
                                            Text(brand, color = DeepGreen, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                Divider(color = LightGreen)
                                Text("HOT PICKS • 250 SAMPLE PRODUCTS", color = Color(0xFF7B19B5), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                                Text("Demo catalogue only • Sample items order nahi kiye ja sakte", color = Color(0xFFB3261E), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                homeSamples.chunked(2).forEach { pair ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                        pair.forEach { sample ->
                                            Card(
                                                Modifier.weight(1f).padding(vertical = 4.dp),
                                                shape = RoundedCornerShape(14.dp),
                                                colors = CardDefaults.cardColors(containerColor = Color(0xFF260044)),
                                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF6F28A8))
                                            ) {
                                                Column(Modifier.fillMaxWidth().padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                                    AsyncImage(
                                                        model = sample.imageUrl,
                                                        contentDescription = sample.name,
                                                        modifier = Modifier.fillMaxWidth().height(122.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF1D0732)),
                                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                                    )
                                                    Text(sample.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 2, minLines = 2)
                                                    Text(sample.category, color = Color(0xFFCBA9E8), fontSize = 9.sp, maxLines = 1)
                                                    Surface(color = Color(0xFFFFE5E3), shape = RoundedCornerShape(6.dp)) {
                                                        Text("NOT AVAILABLE", modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp), color = Color(0xFFB3261E), fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
                                                    }
                                                }
                                            }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                                Text("SHOP ALL PRODUCTS", color = DeepGreen, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                                Text("Home se cart mein add karein ya direct order shuru karein", color = NixeroMuted, fontSize = 10.sp)
                            }
                            TextButton(onClick = { onTab("Shop") }) { Text("See all", color = DeepGreen) }
                        }
                        if (displayProducts.isEmpty()) {
                            Text("Products jald add honge. Owner Dashboard se verified product details aur stock add karein.", color = NixeroMuted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 12.dp))
                        } else {
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                displayProducts.filter { it.stock > 0 }.forEach { product ->
                                    Card(
                                        Modifier.width(158.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8F5FF))
                                    ) {
                                        Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Box(Modifier.fillMaxWidth().height(112.dp).background(Color.White, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                                if (product.imageUrl.isNotBlank()) {
                                                    AsyncImage(model = product.imageUrl, contentDescription = product.name, modifier = Modifier.fillMaxSize())
                                                } else {
                                                    Icon(Icons.Default.ShoppingBag, null, tint = DeepGreen, modifier = Modifier.size(42.dp))
                                                }
                                            }
                                            Text(product.name, color = DeepGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 2)
                                            Text("Rs. " + product.price.toInt().toString(), color = Color(0xFFE65B25), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                            Text("Stock: " + product.stock.toString(), color = FreshGreen, fontSize = 10.sp)
                                            Button(
                                                onClick = { onAddCart(product) },
                                                modifier = Modifier.fillMaxWidth(),
                                                contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp)
                                            ) { Text("Add to Cart", fontSize = 10.sp) }
                                            OutlinedButton(
                                                onClick = { onAddCart(product); onTab("Cart") },
                                                modifier = Modifier.fillMaxWidth(),
                                                contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp)
                                            ) { Text("Order Now", fontSize = 10.sp) }
                                        }
                                    }
                                }
                            }
                        }
                        Text("Daraz se sourcing owner order milne ke baad karega. Sirf verified Nixero catalog products orderable hain.", color = NixeroMuted, fontSize = 10.sp, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }

            when (page) {
                "Categories" -> {
                    val categoryTiles = listOf(
                        ShopCategory("Mobiles", Icons.Default.PhoneAndroid), ShopCategory("Laptops", Icons.Default.Laptop), ShopCategory("Electronics", Icons.Default.Headphones),
                        ShopCategory("Fashion", Icons.Default.Checkroom), ShopCategory("Footwear", Icons.Default.DirectionsWalk), ShopCategory("Bags", Icons.Default.WorkspacePremium),
                        ShopCategory("Home & Living", Icons.Default.Home), ShopCategory("Beauty & Personal Care", Icons.Default.Face), ShopCategory("Smart Watches", Icons.Default.Watch),
                        ShopCategory("Gaming", Icons.Default.SportsEsports), ShopCategory("Sports", Icons.Default.FitnessCenter), ShopCategory("Toys & Games", Icons.Default.Toys)
                    )
                    val categorySamples = when (selectedCategory) {
                        "Mobiles", "Laptops", "Electronics", "Smart Watches", "Gaming" -> "Tech & Gadgets"
                        "Fashion", "Footwear", "Bags" -> "Fashion Studio"
                        "Home & Living" -> "Home & Decor"
                        "Beauty & Personal Care" -> "Beauty & Care"
                        "Sports" -> "Sports & Fitness"
                        else -> selectedCategory
                    }
                    val matchingProducts = displayProducts.filter { product ->
                        product.category.equals(categorySamples, ignoreCase = true) ||
                            product.category.contains(selectedCategory, ignoreCase = true) ||
                            (selectedCategory == "Mobiles" && product.category.contains("mobile", true)) ||
                            (selectedCategory == "Laptops" && product.category.contains("laptop", true)) ||
                            (selectedCategory == "Electronics" && product.category.contains("elect", true)) ||
                            (selectedCategory == "Footwear" && product.category.contains("shoe", true)) ||
                            (selectedCategory == "Bags" && product.category.contains("bag", true)) ||
                            (selectedCategory == "Smart Watches" && product.name.contains("watch", true)) ||
                            (selectedCategory == "Gaming" && product.category.contains("gaming", true)) ||
                            (selectedCategory == "Sports" && product.category.contains("sport", true))
                    }
                    val matchingSamples = homeSamples.filter { it.category == categorySamples }
                    Column(Modifier.fillMaxSize().background(Color(0xFF10001F)).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (selectedCategory.isBlank()) {
                            OutlinedTextField(value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Search categories...") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, shape = RoundedCornerShape(28.dp))
                            Card(Modifier.fillMaxWidth().height(142.dp), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF31005C)), border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFD000FF))) {
                                Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("🛍️", fontSize = 55.sp, modifier = Modifier.weight(0.9f))
                                    Column(Modifier.weight(1.2f), horizontalAlignment = Alignment.End) { Text("Categories", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold); Text("Find what you love", color = Color(0xFFE6C5FF), fontSize = 15.sp); Text("NEXORA MARKET", color = Color(0xFFE040FF), fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                }
                            }
                            categoryTiles.filter { it.name.contains(search, ignoreCase = true) }.chunked(3).forEach { rowItems ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    rowItems.forEach { category ->
                                        Card(Modifier.weight(1f).height(126.dp).clickable { onCategory(category.name) }, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF240044)), border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFB000F5))) {
                                            Box(Modifier.fillMaxSize()) {
                                                AsyncImage(model = categoryImageUrl(category.name), contentDescription = category.name, modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                                                Box(Modifier.fillMaxSize().background(Color(0x990F001C)))
                                                Text(category.name, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.align(Alignment.BottomStart).padding(start = 9.dp, end = 27.dp, bottom = 10.dp), maxLines = 2)
                                                Surface(Modifier.align(Alignment.TopEnd).padding(7.dp).size(23.dp), shape = RoundedCornerShape(50), color = Color(0xFFB000F5)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.ArrowForward, null, tint = Color.White, modifier = Modifier.size(15.dp)) } }
                                            }
                                        }
                                    }
                                    repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                            Text("Sample category catalogue • Products may not be available", color = Color(0xFFCBA9E8), fontSize = 10.sp)
                        } else {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { onCategory("") }) { Icon(Icons.Default.ArrowBack, null); Text("All categories") }
                                Spacer(Modifier.weight(1f))
                                Text("NEXORA CATALOGUE", color = Color(0xFFE040FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(selectedCategory, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                            Text("Products in this category", color = Color(0xFFE6C5FF), fontSize = 12.sp)
                            val catalogueItems = matchingProducts + matchingSamples
                            if (catalogueItems.isEmpty()) {
                                Text("Is category mein abhi products add nahi huay.", color = Color(0xFFE6C5FF), fontSize = 13.sp)
                            } else {
                                catalogueItems.chunked(2).forEach { rowItems ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        rowItems.forEach { product ->
                                            val isSample = product.id.startsWith("demo-")
                                            Card(Modifier.weight(1f).clickable {
                                                selectedProduct = product
                                                onProductViewed(product)
                                                onTab("Product Details")
                                            }, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF240044)), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF9D35D8))) {
                                                Column(Modifier.padding(9.dp)) {
                                                    AsyncImage(model = product.imageUrl, contentDescription = product.name, modifier = Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(12.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                                                    Text(product.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                                                    Text(if (isSample || product.stock <= 0) "NOT AVAILABLE" else "Available • Stock: ${product.stock}", color = if (isSample || product.stock <= 0) Color(0xFFFF9AAB) else Color(0xFFB9FFCE), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                    if (!isSample) Text("Rs. ${product.price}", color = Color(0xFFE6C5FF), fontSize = 11.sp)
                                                }
                                            }
                                        }
                                        if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                            Text("Demo samples order nahi kiye ja sakte. Sirf real, in-stock store listings available hon to order karein.", color = Color(0xFFCBA9E8), fontSize = 10.sp)
                        }
                    }
                }
                "Vouchers" -> {
                    Column(Modifier.fillMaxSize().background(Color(0xFF10001F)).verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("DEALS & VOUCHERS", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF39006A)), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD000FF))) {
                            Column(Modifier.padding(18.dp)) {
                                Text("Big Deals • Smart Shopping", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                                Text("Browse verified offers when available.", color = Color(0xFFE6C5FF), fontSize = 12.sp)
                            }
                        }
                        Text("Available offers will appear here after they are added by the store.", color = Color(0xFFE6C5FF), fontSize = 13.sp)
                    }
                }
                "Mall" -> NixeroMallScreen(
                    products = displayProducts,
                    onOpenProduct = { product ->
                        selectedProduct = product
                        onProductViewed(product)
                        onTab("Product Details")
                    },
                    onAddCart = onAddCart
                )

                "Product Details" -> {
                    val product = selectedProduct
                    if (product == null) {
                        Column(Modifier.fillMaxSize().padding(20.dp)) {
                            Text("Product unavailable", color = DeepGreen, fontWeight = FontWeight.Bold)
                            Button(onClick = { onTab("Shop") }) { Text("Back to shop") }
                        }
                    } else {
                        LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    TextButton(onClick = { onTab("Shop") }) {
                                        Icon(Icons.Default.ArrowBack, null)
                                        Spacer(Modifier.width(5.dp))
                                        Text("Back to shop")
                                    }
                                    Text("NEXORA PRODUCT", color = FreshGreen, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                                }
                                Card(
                                    Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(22.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White)
                                ) {
                                    Box(
                                        Modifier.fillMaxWidth().height(270.dp).background(LightGreen),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (product.imageUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = product.imageUrl,
                                                contentDescription = product.name,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(Icons.Default.ShoppingBag, null, tint = DeepGreen, modifier = Modifier.size(76.dp))
                                        }
                                    }
                                }
                            }
                            item {
                                Text(product.category.ifBlank { "Nixero collection" }.uppercase(), color = FreshGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Text(product.name, color = DeepGreen, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                                Text("Rs. ${product.price}", color = Color(0xFFE65B25), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        if (product.stock > 0) "Available • ${product.stock} in stock" else "Currently unavailable",
                                        color = if (product.stock > 0) FreshGreen else Color.Red,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    )
                                    Text("Cash on Delivery", color = DeepGreen, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Divider(color = Color(0xFFE7ECE8))
                                Text("Product information", color = DeepGreen, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                Text("Category: ${product.category.ifBlank { "General" }}", color = NixeroMuted, fontSize = 13.sp)
                                Text("Stock availability is updated from the Nixero seller listing. Order payment is currently Cash on Delivery.", color = NixeroMuted, fontSize = 12.sp)
                            }
                            item {
                                Button(onClick = { if (!product.id.startsWith("demo-")) onAddCart(product) }, enabled = product.stock > 0 && !product.id.startsWith("demo-"), modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Default.AddShoppingCart, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Add to Cart")
                                }
                                OutlinedButton(onClick = {
                                    val user = firebaseAuth.currentUser
                                    if (user == null) wishlistFeedback = "Please log in to use your wishlist."
                                    else firestore.collection("wishlists").document(user.uid).collection("items").document(product.id)
                                        .set(hashMapOf("productId" to product.id, "name" to product.name, "price" to product.price, "category" to product.category, "savedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()))
                                        .addOnSuccessListener { wishlistFeedback = "Added to your wishlist." }
                                        .addOnFailureListener { wishlistFeedback = "Couldn't save your wishlist item. Please try again later." }
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Default.FavoriteBorder, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Add to Wishlist")
                                }
                                Text(wishlistFeedback, color = FreshGreen, fontSize = 12.sp)
                                TextButton(onClick = { onTab("Shop") }) { Text("Continue shopping") }
                            }
                        }
                    }
                }

                "Account" -> LazyColumn(
                    Modifier.fillMaxSize().background(Color(0xFFF2F2F6)),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    contentPadding = PaddingValues(bottom = 18.dp)
                ) {
                    item {
                        Row(
                            Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 18.dp, vertical = 17.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(48.dp).background(LightGreen, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.AccountCircle, null, tint = DeepGreen, modifier = Modifier.size(38.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        FirebaseAuth.getInstance().currentUser?.displayName
                                            ?: FirebaseAuth.getInstance().currentUser?.email?.substringBefore("@")
                                            ?: "Nixero Customer",
                                        fontSize = 20.sp, color = Color(0xFF171717), fontWeight = FontWeight.Bold
                                    )
                                    Text(FirebaseAuth.getInstance().currentUser?.email ?: "Welcome to Nixero", color = Color.Gray, fontSize = 12.sp)
                                }
                            }
                            IconButton(onClick = { onTab("Settings") }) {
                                Icon(Icons.Default.Settings, "Settings", tint = Color.DarkGray, modifier = Modifier.size(27.dp))
                            }
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth().padding(horizontal = 9.dp), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = DeepGreen)) {
                            Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("YOUR NIXERO ACCOUNT", color = NixeroLime, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                                    Text("Orders, profile & favourites", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    Text("${orderSummaries.size} order(s) • ${products.size} store product(s)", color = Color(0xFFE8DDF8), fontSize = 11.sp)
                                }
                                Button(onClick = { onTab("My Profile") }, colors = ButtonDefaults.buttonColors(containerColor = NixeroLime, contentColor = DeepGreen)) {
                                    Text("Edit profile")
                                }
                            }
                        }
                    }
                    item {
                        Row(
                            Modifier.fillMaxWidth().background(Color.White).horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 13.dp),
                            horizontalArrangement = Arrangement.spacedBy(17.dp)
                        ) {
                            MarketplaceAccountShortcut("Nixero Deals", Icons.Default.LocalOffer) { onTab("Vouchers") }
                            MarketplaceAccountShortcut("Daily Picks", Icons.Default.CardGiftcard) { onTab("Shop") }
                            MarketplaceAccountShortcut("Nixero Shop", Icons.Default.Storefront) { onTab("Categories") }
                            MarketplaceAccountShortcut("Pay Utilities", Icons.Default.Receipt) { onTab("Payment Methods") }
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth().padding(horizontal = 9.dp), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(17.dp)) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 13.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("My Orders", color = Color(0xFF171717), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    TextButton(onClick = { onTab("Orders") }) { Text("View All Orders  ›", color = Color.Gray) }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    MarketplaceAccountShortcut("To Pay", Icons.Default.AccountBalanceWallet) { onTab("Orders") }
                                    MarketplaceAccountShortcut("To Ship", Icons.Default.Inventory2) { onTab("Orders") }
                                    MarketplaceAccountShortcut("To Receive", Icons.Default.LocalShipping) { onTab("Orders") }
                                    MarketplaceAccountShortcut("To Review", Icons.Default.ChatBubbleOutline) { onTab("Orders") }
                                    MarketplaceAccountShortcut("Returns", Icons.Default.AssignmentReturn) { onTab("Orders") }
                                }
                            }
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth().padding(horizontal = 9.dp), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(17.dp)) {
                            Column(Modifier.padding(14.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Recently Viewed", color = Color(0xFF171717), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    TextButton(onClick = { onTab("Recently Viewed") }) { Text("View More  ›", color = Color.Gray) }
                                }
                                if (products.isEmpty()) {
                                    Text("Products yahan nazar aayenge jab store mein add honge.", color = Color.Gray, fontSize = 12.sp)
                                } else {
                                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                                        products.take(6).forEach { product ->
                                            Column(Modifier.width(118.dp).clickable { selectedProduct = product; onProductViewed(product); onTab("Product Details") }) {
                                                Box(Modifier.fillMaxWidth().height(105.dp).background(Color(0xFFF2F2F2), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                                                    if (product.imageUrl.isNotBlank()) AsyncImage(model = product.imageUrl, contentDescription = product.name, modifier = Modifier.fillMaxSize())
                                                    else Icon(Icons.Default.ShoppingBag, null, tint = Color.LightGray, modifier = Modifier.size(42.dp))
                                                }
                                                Text(product.name, maxLines = 2, fontSize = 12.sp, color = Color.DarkGray)
                                                Text("Rs. ${product.price}", color = Color(0xFFE34B61), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth().padding(horizontal = 9.dp), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(17.dp)) {
                            Column(Modifier.padding(15.dp)) {
                                Text("Nixero Wallet  ◉", color = Color(0xFF171717), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(12.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Column(Modifier.weight(1f).background(Color(0xFFF6F6F6), RoundedCornerShape(11.dp)).padding(12.dp)) {
                                        Text("Nixero Wallet", color = Color.Gray, fontSize = 12.sp)
                                        Text("Not available yet", color = Color.DarkGray, fontWeight = FontWeight.SemiBold)
                                    }
                                    Column(Modifier.weight(1f).background(Color(0xFFF6F6F6), RoundedCornerShape(11.dp)).padding(12.dp)) {
                                        Text("Payment Options", color = Color.Gray, fontSize = 12.sp)
                                        Text("Cash on Delivery", color = Color.DarkGray, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                TextButton(onClick = { onTab("Payment Methods") }) { Text("View payment options") }
                            }
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth().padding(horizontal = 9.dp), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(17.dp)) {
                            Column(Modifier.padding(vertical = 7.dp)) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    MarketplaceAccountShortcut("My Messages", Icons.Default.Email) { onTab("Messages") }
                                    MarketplaceAccountShortcut("Nixero Picks", Icons.Default.Star) { onTab("Shop") }
                                    MarketplaceAccountShortcut("Pickup Points", Icons.Default.Place) { onTab("Address Book") }
                                    MarketplaceAccountShortcut("Seller Center", Icons.Default.Storefront) { onTab("Seller Center") }
                                }
                                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    MarketplaceAccountShortcut("Help Centre", Icons.Default.Help) { onTab("Messages") }
                                    MarketplaceAccountShortcut("Customer Care", Icons.Default.SupportAgent) { onTab("Messages") }
                                    MarketplaceAccountShortcut("My Reviews", Icons.Default.RateReview) { onTab("Orders") }
                                    MarketplaceAccountShortcut("Buy More", Icons.Default.ShoppingCart) { onTab("Shop") }
                                }
                            }
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth().padding(horizontal = 9.dp), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(17.dp)) {
                            Column {
                                AccountMenuRow("My Profile", Icons.Default.Person) { onTab("My Profile") }
                                AccountMenuRow("Become a Seller", Icons.Default.Storefront) { onTab("Seller Center") }
                                AccountMenuRow("My Orders", Icons.Default.Receipt) { onTab("Orders") }
                                AccountMenuRow("My Wishlist", Icons.Default.Favorite) { onTab("Wishlist") }
                                AccountMenuRow("My Vouchers & Coupons", Icons.Default.LocalOffer) { onTab("Vouchers") }
                                AccountMenuRow("Address Book", Icons.Default.LocationOn) { onTab("Address Book") }
                                AccountMenuRow("Payment Methods", Icons.Default.CreditCard) { onTab("Payment Methods") }
                                AccountMenuRow("Recently Viewed", Icons.Default.History) { onTab("Recently Viewed") }
                                AccountMenuRow("Settings & Privacy", Icons.Default.Settings) { onTab("Settings") }
                            }
                        }
                    }
                    item {
                        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
                            Icon(Icons.Default.Logout, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Logout")
                        }
                    }
                }

                "Cart" -> LazyColumn(
                    Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            Text("My Cart", fontSize = 23.sp, color = DeepGreen, fontWeight = FontWeight.Bold)
                            Text("${cart.size} items • Daraz-style order summary", color = NixeroMuted, fontSize = 12.sp)
                            Text("Country: " + selectedCountry + " • Currency: " + (countryCurrency[selectedCountry] ?: "PKR"), color = DeepGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Card(Modifier.fillMaxWidth().padding(top = 8.dp), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(14.dp)) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Items subtotal", color = NixeroMuted); Text("Rs. ${"%.0f".format(cart.sumOf { it.price })}", color = DeepGreen, fontWeight = FontWeight.Bold) }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Delivery fee", color = NixeroMuted); Text("Confirmed at dispatch", color = NixeroMuted, fontSize = 11.sp) }
                                    Divider(color = LightGreen)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Total", color = DeepGreen, fontWeight = FontWeight.ExtraBold); Text("Rs. ${"%.0f".format(cart.sumOf { it.price })}", color = DeepGreen, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) }
                                }
                            }
                            if (selectedCountry != "Pakistan") Text("International order requests are accepted. Delivery and COD availability must be confirmed manually before dispatch. Product prices remain in PKR; currency conversion is not enabled.", color = Color(0xFF9A5A00), fontSize = 12.sp)
                        }
                    }
                    if (cart.isEmpty()) {
                        item {
                            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.ShoppingCart, null, tint = DeepGreen, modifier = Modifier.size(42.dp))
                                    Text("Your cart is empty", color = DeepGreen, fontWeight = FontWeight.Bold)
                                    Text("Add products to your cart and check out here.", color = NixeroMuted, fontSize = 12.sp)
                                    Button(onClick = { onTab("Home") }) { Text("Continue Shopping") }
                                }
                            }
                        }
                    }
                    items(cart.distinctBy { it.id }) { product ->
                        val quantity = cart.count { it.id == product.id }
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (product.imageUrl.isNotBlank()) {
                                    AsyncImage(model = product.imageUrl, contentDescription = product.name, modifier = Modifier.size(92.dp).background(Color(0xFFF5F0FC), RoundedCornerShape(10.dp)))
                                } else {
                                    Box(Modifier.size(92.dp).background(Color(0xFFF5F0FC), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.ShoppingBag, null, tint = DeepGreen)
                                    }
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(product.name, color = DeepGreen, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                    Text(product.category, color = NixeroMuted, fontSize = 11.sp)
                                    Text("Rs. ${"%.0f".format(product.price)}", color = DeepGreen, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                    Text("Subtotal: Rs. ${"%.0f".format(product.price * quantity)}", color = NixeroMuted, fontSize = 11.sp)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { onRemoveCart(product) }, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Remove, "Decrease quantity") }
                                        Text(quantity.toString(), fontWeight = FontWeight.Bold)
                                        IconButton(onClick = { onAddCart(product) }, enabled = quantity < (products.firstOrNull { it.id == product.id }?.stock ?: 0), modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Add, "Increase quantity") }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.LocationOn, null, tint = DeepGreen)
                                    Spacer(Modifier.width(7.dp))
                                    Text("Delivery address", color = DeepGreen, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                }
                                Text("Country: $selectedCountry. Enter a complete address including city, region/state and postal code.", color = NixeroMuted, fontSize = 12.sp)
                                OutlinedTextField(value = checkoutName, onValueChange = { checkoutName = it }, label = { Text("Receiver full name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                OutlinedTextField(value = checkoutPhone, onValueChange = { checkoutPhone = it }, label = { Text("Mobile number") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                                OutlinedTextField(value = checkoutAddress, onValueChange = { checkoutAddress = it }, label = { Text("Street / Area / City / State / Postal Code") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                                Text("Delivery preference", color = DeepGreen, fontWeight = FontWeight.Bold)
                                listOf("Standard Delivery", "Express Delivery").forEach { method ->
                                    Row(Modifier.fillMaxWidth().clickable { selectedDeliveryMethod = method }, verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(selected = selectedDeliveryMethod == method, onClick = { selectedDeliveryMethod = method })
                                        Text(method + " (request only — availability and charges confirmed by seller)", color = NixeroMuted, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                        Text("Payment method", color = DeepGreen, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White)
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    Modifier.fillMaxWidth().clickable { selectedPaymentMethod = "Cash on Delivery" },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selectedPaymentMethod == "Cash on Delivery",
                                        onClick = { selectedPaymentMethod = "Cash on Delivery" }
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text("Cash on Delivery", color = DeepGreen, fontWeight = FontWeight.SemiBold)
                                        Text(if (selectedCountry == "Pakistan") "Pay when your order is delivered." else "International COD is not guaranteed; seller must confirm courier support before dispatch.", color = NixeroMuted, fontSize = 12.sp)
                                    }
                                    Text(if (selectedCountry == "Pakistan") "Available" else "Confirm", color = if (selectedCountry == "Pakistan") FreshGreen else Color(0xFF9A5A00), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Divider(color = Color(0xFFE7ECE8))
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = false, onClick = null, enabled = false)
                                    Column(Modifier.weight(1f)) {
                                        Text("Online Payment", color = NixeroMuted, fontWeight = FontWeight.SemiBold)
                                        Text("Coming Soon — online payments will be added soon.", color = Color(0xFFE07827), fontSize = 12.sp)
                                    }
                                    Text("Soon", color = NixeroMuted, fontSize = 11.sp)
                                }
                            }
                        }
                        Button(
                            onClick = {
                                val user = firebaseAuth.currentUser
                                if (user == null) {
                                    checkoutMessage = "Please log in before placing your order."
                                } else if (cart.isEmpty()) {
                                    checkoutMessage = "Your cart is empty."
                                } else if (selectedCountry != "Pakistan") {
                                    checkoutMessage = "Filhal delivery sirf Pakistan mein available hai. Please Pakistan select karein."
                                } else if (selectedPaymentMethod != "Cash on Delivery") {
                                    checkoutMessage = "Filhal sirf Cash on Delivery available hai."
                                } else if (checkoutName.trim().length < 2 || checkoutName.trim().length > 80) {
                                    checkoutMessage = "Please enter a name between 2 and 80 characters."
                                } else if (checkoutPhone.filter { it.isDigit() }.length !in 7..15) {
                                    checkoutMessage = "Please enter a valid phone number (7–15 digits)."
                                } else if (checkoutAddress.trim().length < 8 || checkoutAddress.trim().length > 300) {
                                    checkoutMessage = "Please enter a complete address (8–300 characters)."
                                } else if (checkoutCartIssue(cart, products) != null) {
                                    checkoutMessage = checkoutCartIssue(cart, products)
                                        ?: "Please review your cart and try again."
                                } else {
                                    placingOrder = true
                                    checkoutMessage = ""
                                    val itemData = cart.distinctBy { it.id }.map { product ->
                                        hashMapOf<String, Any>(
                                            "productId" to product.id,
                                            "name" to product.name,
                                            "price" to product.price,
                                            "category" to product.category,
                                            "quantity" to cart.count { it.id == product.id },
                                            "sellerId" to product.sellerId
                                        )
                                    }
                                    val orderData = hashMapOf<String, Any>(
                                        "country" to selectedCountry,
                                        "currency" to (countryCurrency[selectedCountry] ?: "PKR"),
                                        "priceCurrency" to "PKR",
                                        "deliveryMethod" to selectedDeliveryMethod,
                                        "deliveryConfirmationRequired" to (selectedCountry != "Pakistan"),
                                        "userId" to user.uid,
                                        "userEmail" to (user.email ?: ""),
                                        "customerName" to checkoutName.trim(),
                                        "phone" to checkoutPhone.trim(),
                                        "address" to checkoutAddress.trim(),
                                        "items" to itemData,
                                        "sellerIds" to itemData.mapNotNull { it["sellerId"] as? String }.filter { it.isNotBlank() }.distinct(),
                                        "total" to cart.sumOf { it.price },
                                        "deliveryAddress" to checkoutAddress.trim(),
                                        "status" to "Pending",
                                        "paymentMethod" to selectedPaymentMethod,
                                        "paymentConfirmationRequired" to (selectedCountry != "Pakistan"),
                                        "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                                    )
                                    val orderRef = firestore.collection("orders").document(checkoutOrderId)
                                    val orderBatch = firestore.batch()
                                    orderBatch.set(orderRef, orderData)
                                    val sellerIds = itemData.mapNotNull { it["sellerId"] as? String }.filter { it.isNotBlank() }.distinct()
                                    sellerIds.forEach { sellerId ->
                                        val sellerItems = itemData.filter { it["sellerId"] == sellerId }
                                        val sellerTotal = cart.filter { it.sellerId == sellerId }.sumOf { it.price }
                                        val sellerOrder = hashMapOf<String, Any>(
                                            "orderId" to checkoutOrderId,
                                            "sellerId" to sellerId,
                                            "userId" to user.uid,
                                            "customerName" to checkoutName.trim(),
                                            "phone" to checkoutPhone.trim(),
                                            "address" to checkoutAddress.trim(),
                                            "items" to sellerItems,
                                            "total" to sellerTotal,
                                            "status" to "Pending",
                                            "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                                        )
                                        orderBatch.set(firestore.collection("sellerOrders").document(sellerId).collection("orders").document(checkoutOrderId), sellerOrder)
                                    }
                                    orderBatch.commit()
                                        .addOnSuccessListener {
                                            placingOrder = false
                                            checkoutOrderId = java.util.UUID.randomUUID().toString()
                                            checkoutMessage = "Your order has been placed. You can track its status in My Orders."
                                            onClearCart()
                                            onTab("Orders")
                                        }
                                        .addOnFailureListener { error ->
                                            // Network response lost ho sakta hai jab order Firestore mein save ho chuka ho.
                                            firestore.collection("orders").document(checkoutOrderId).get()
                                                .addOnSuccessListener { existingOrder ->
                                                    placingOrder = false
                                                    if (existingOrder.exists() && existingOrder.getString("userId") == user.uid) {
                                                        checkoutOrderId = java.util.UUID.randomUUID().toString()
                                                        checkoutMessage = "Order pehle hi submit ho chuka hai. My Orders mein status dekhein."
                                                        onClearCart()
                                                        onTab("Orders")
                                                    } else {
                                                        checkoutMessage = error.localizedMessage ?: "We couldn't place your order. Please try again."
                                                    }
                                                }
                                                .addOnFailureListener { checkError ->
                                                    placingOrder = false
                                                    checkoutMessage = "We couldn't verify your order status. Please check My Orders before trying again."
                                                }
                                        }
                                }
                            },
                            enabled = !placingOrder && cart.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (placingOrder) "Submitting..." else "Place Order")
                        }
                        Text(checkoutMessage, color = if (checkoutMessage.contains("ho gaya")) DeepGreen else Color.Red)
                        Text("Cash on Delivery is available. Online payment is coming soon.", color = Color.Gray, fontSize = 12.sp)
                    }
                }

                "Orders" -> LazyColumn(
                    Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Text("My Orders", fontSize = 23.sp, color = DeepGreen, fontWeight = FontWeight.Bold)
                        TextButton(onClick = {
                            if (Build.VERSION.SDK_INT >= 33) {
                                (localContext as? Activity)?.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 902)
                            }
                        }) { Text("Enable order notifications") }
                    }
                    if (signedInUser == null) {
                        item { Text("Please log in to view your orders.") }
                    } else if (orderLoadMessage.isNotBlank()) {
                        item { Text(orderLoadMessage, color = Color.Red) }
                    } else if (loadingOrders) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("Loading your orders...", color = NixeroMuted)
                            }
                        }
                    } else if (orderSummaries.isEmpty()) {
                        item { Text("You don't have any orders yet.") }
                    } else {
                        items(orderSummaries) { order ->
                            var expandedReview by remember(order.id) { mutableStateOf(false) }
                            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Order #${order.id.takeLast(6)} • Rs. ${order.total}", color = DeepGreen, fontWeight = FontWeight.Bold)
                                    if (order.items.isNotBlank()) Text(order.items, color = NixeroMuted, fontSize = 12.sp)
                                    Text(order.status, color = FreshGreen, fontWeight = FontWeight.SemiBold)
                                    if (order.status == "Out for Delivery") {
                                        Text("Aapka order delivery ke liye nikal chuka hai aur jald aap tak pohanch jayega. Barah-e-karam delivery receive karne ke liye available rahen.", color = DeepGreen, fontSize = 12.sp)
                                    } else if (order.status == "Shipped") {
                                        Text("Aapka order dispatch ho chuka hai. Delivery ke liye jald aap tak pohanch jayega.", color = DeepGreen, fontSize = 12.sp)
                                    }
                                    Text(order.created, color = NixeroMuted, fontSize = 11.sp)
                                    var orderRequestSubmitting by remember(order.id) { mutableStateOf(false) }
                                    var orderRequestFeedback by remember(order.id) { mutableStateOf("") }
                                    val canRequestCancellation = order.status in listOf("Pending", "Confirmed")
                                    if (canRequestCancellation || order.status == "Delivered") {
                                        OutlinedButton(
                                            enabled = !orderRequestSubmitting,
                                            onClick = {
                                                val user = signedInUser
                                                if (user == null) {
                                                    orderRequestFeedback = "Please log in again to contact support."
                                                } else {
                                                    orderRequestSubmitting = true
                                                    val requestType = if (order.status == "Delivered") "RETURN / REFUND REQUEST" else "CANCELLATION REQUEST"
                                                    val requestText = "$requestType for order #${order.id}. Current order status: ${order.status}. Please review this request and contact the customer."
                                                    firestore.collection("messages").add(hashMapOf(
                                                        "userId" to user.uid,
                                                        "userEmail" to (user.email ?: ""),
                                                        "text" to requestText,
                                                        "sender" to "customer",
                                                        "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                                                    )).addOnSuccessListener {
                                                        orderRequestSubmitting = false
                                                        orderRequestFeedback = "Request sent to customer support. The order status will not change until it is reviewed."
                                                    }.addOnFailureListener { error ->
                                                        orderRequestSubmitting = false
                                                        orderRequestFeedback = "Request could not be sent: ${error.localizedMessage ?: "Please try again."}"
                                                    }
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(if (orderRequestSubmitting) "Sending request..." else if (order.status == "Delivered") "Request return / refund" else "Request cancellation")
                                        }
                                    }
                                    if (orderRequestFeedback.isNotBlank()) {
                                        Text(orderRequestFeedback, color = if (orderRequestFeedback.startsWith("Request sent")) FreshGreen else Color(0xFFB3261E), fontSize = 11.sp)
                                    }
                                    val terminalStatus = order.status.equals("Cancelled", true) || order.status.equals("Rejected", true)
                                    if (terminalStatus) {
                                        Text("This order is ${order.status.lowercase()}. Please contact support if you need help.", color = Color(0xFFB3261E), fontSize = 12.sp)
                                    } else {
                                        val stages = listOf("Pending", "Confirmed", "Processing", "Shipped", "Out for Delivery", "Delivered")
                                        val currentStage = stages.indexOf(order.status).coerceAtLeast(0)
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                            stages.forEachIndexed { index, stage ->
                                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Box(Modifier.fillMaxWidth().height(5.dp).background(if (index <= currentStage) FreshGreen else Color(0xFFE2E8E3), RoundedCornerShape(5.dp)))
                                                    Text(stage, fontSize = 8.sp, color = if (index <= currentStage) DeepGreen else NixeroMuted, maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                    if (order.status == "Delivered") {
                                        if (order.id in reviewedOrderIds) Text("Thank you! Your review has been submitted.", color = FreshGreen, fontSize = 12.sp)
                                        else {
                                            TextButton(onClick = { expandedReview = !expandedReview }) { Text(if (expandedReview) "Close review" else "Rate and review this order") }
                                            if (expandedReview) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                    (1..5).forEach { star ->
                                                        IconButton(onClick = { reviewRatings = reviewRatings + (order.id to star) }) {
                                                            Icon(Icons.Default.Star, "${star} star", tint = if (star <= (reviewRatings[order.id] ?: 5)) Color(0xFFFFB300) else Color.LightGray)
                                                        }
                                                    }
                                                }
                                                OutlinedTextField(value = reviewDrafts[order.id] ?: "",
                                                    onValueChange = { reviewDrafts = reviewDrafts + (order.id to it.take(1000)) },
                                                    label = { Text("Write your review") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                                                Button(enabled = (reviewDrafts[order.id] ?: "").trim().length >= 3 && order.id !in reviewSubmittingIds, onClick = {
                                                    val uid = signedInUser?.uid ?: return@Button
                                                    reviewSubmittingIds = reviewSubmittingIds + order.id
                                                    firestore.collection("reviews").document("${uid}_${order.id}").set(hashMapOf(
                                                        "userId" to uid, "orderId" to order.id,
                                                        "rating" to (reviewRatings[order.id] ?: 5),
                                                        "review" to (reviewDrafts[order.id] ?: "").trim(),
                                                        "items" to order.items.take(2000),
                                                        "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                                                    )).addOnSuccessListener {
                                                        reviewSubmittingIds = reviewSubmittingIds - order.id
                                                         reviewDrafts = reviewDrafts - order.id
                                                         reviewedOrderIds = reviewedOrderIds + order.id
                                                        expandedReview = false
                                                    }.addOnFailureListener {
                                                         reviewSubmittingIds = reviewSubmittingIds - order.id
                                                         orderLoadMessage = "Couldn't save your review: " + (it.localizedMessage ?: "Please try again.")
                                                     }
                                                }, modifier = Modifier.fillMaxWidth()) { Text(if (order.id in reviewSubmittingIds) "Submitting..." else "Submit review") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "Messages" -> CustomerMessagesScreen(onLogin = { onTab("login") }, onTab = onTab)

                "My Profile" -> CustomerProfileScreen()

                "Wishlist" -> CustomerWishlistScreen(products = products, onAddCart = onAddCart)

                "Address Book" -> CustomerAddressScreen()

                "Vouchers" -> CustomerVouchersScreen()

                "Settings" -> CustomerSettingsScreen(onLogout = onLogout)

                "Payment Methods" -> CustomerPaymentInfoScreen()

                "Recently Viewed" -> CustomerRecentlyViewedScreen(products = products, onAddCart = onAddCart)

                "Seller Center" -> SellerCenterScreen()

                else -> {
                    val matchingProducts = displayProducts.filter {
                        (selectedCategory.isBlank() || it.category == selectedCategory) &&
                            (search.isBlank() ||
                                it.name.contains(search.trim(), true) ||
                                it.category.contains(search.trim(), true)) &&
                            (availabilityFilter == "All" ||
                                (availabilityFilter == "Available" && !it.id.startsWith("demo-") && it.stock > 0) ||
                                (availabilityFilter == "Not available" && (it.id.startsWith("demo-") || it.stock <= 0)))
                    }
                    val filtered = when (sortMode) {
                        "Price: Low to High" -> matchingProducts.sortedBy { it.price }
                        "Price: High to Low" -> matchingProducts.sortedByDescending { it.price }
                        "Name: A to Z" -> matchingProducts.sortedBy { it.name.lowercase() }
                        else -> matchingProducts
                    }

                    LazyColumn(
                        Modifier.fillMaxSize().padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(28.dp),
                                colors = CardDefaults.cardColors(containerColor = DeepGreen)
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("THE NIXERO EDIT", color = NixeroLime, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                                    Text("Good finds.\nGreat everyday.", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 34.sp)
                                    Text("Discover useful things, chosen for everyday living.", color = Color(0xFFE1F3E6), fontSize = 13.sp)
                                    Button(
                                        onClick = { onTab("Categories") },
                                        colors = ButtonDefaults.buttonColors(containerColor = NixeroLime, contentColor = DeepGreen)
                                    ) {
                                        Text("Explore collection")
                                        Spacer(Modifier.width(6.dp))
                                        Icon(Icons.Default.ArrowForward, null)
                                    }
                                }
                            }
                        }

                        item {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Shop by category", color = DeepGreen, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                TextButton(onClick = { onCategory("") }) { Text("View all") }
                            }
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                categories.forEach { category ->
                                    FilterChip(
                                        selected = selectedCategory == category.name,
                                        onClick = { onCategory(if (selectedCategory == category.name) "" else category.name) },
                                        label = { Text(category.name, maxLines = 1) },
                                        leadingIcon = { Icon(category.icon, null, modifier = Modifier.size(18.dp)) }
                                    )
                                }
                            }
                        }

                        item {
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                categories.forEach { category ->
                                    Card(
                                        modifier = Modifier.width(112.dp).clickable { onCategory(category.name) },
                                        shape = RoundedCornerShape(17.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color.White)
                                    ) {
                                        Column(Modifier.fillMaxWidth().padding(7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Box(Modifier.fillMaxWidth().height(78.dp).background(LightGreen, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                                                AsyncImage(model = categoryImageUrl(category.name), contentDescription = category.name, modifier = Modifier.fillMaxSize())
                                            }
                                            Spacer(Modifier.height(7.dp))
                                            Text(category.name, color = DeepGreen, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }

                item {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    Icons.Default.LocalShipping to "Delivery updates",
                                    Icons.Default.VerifiedUser to "Secure ordering",
                                    Icons.Default.SupportAgent to "Customer support"
                                ).forEach { (icon, label) ->
                                    Card(
                                        modifier = Modifier.weight(1f),
                                        colors = CardDefaults.cardColors(containerColor = Color.White)
                                    ) {
                                        Column(
                                            Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 5.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(icon, null, tint = FreshGreen, modifier = Modifier.size(22.dp))
                                            Spacer(Modifier.height(5.dp))
                                            Text(label, color = DeepGreen, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 11.sp)
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        if (selectedCategory.isBlank()) "Picked for you" else selectedCategory,
                                        color = DeepGreen,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 19.sp
                                    )
                                    Text("${filtered.size} products to explore", color = Color.Gray, fontSize = 12.sp)
                                }
                                Box {
                                    OutlinedButton(onClick = { sortExpanded = true }) {
                                        Icon(Icons.Default.Sort, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Sort")
                                    }
                                    DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                                        listOf("Recommended", "Price: Low to High", "Price: High to Low", "Name: A to Z").forEach { option ->
                                            DropdownMenuItem(text = { Text(option) }, onClick = {
                                                sortMode = option
                                                sortExpanded = false
                                            })
                                        }
                                    }
                                }
                            }
                            Text("Sort: " + sortMode, color = NixeroMuted, fontSize = 11.sp)
                            Text("Availability", color = DeepGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("All", "Available", "Not available").forEach { option ->
                                    FilterChip(
                                        selected = availabilityFilter == option,
                                        onClick = { availabilityFilter = option },
                                        label = { Text(option) }
                                    )
                                }
                            }
                        }

                        if (filtered.isEmpty()) {
                            item {
                                Card(
                                    Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = Color.White)
                                ) {
                                    Column(
                                        Modifier.fillMaxWidth().padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(Icons.Default.Inventory2, null, tint = FreshGreen, modifier = Modifier.size(38.dp))
                                        Spacer(Modifier.height(8.dp))
                                        Text("Nothing here just yet", color = DeepGreen, fontWeight = FontWeight.Bold)
                                        Text("Try another category or search term.", color = Color.Gray, fontSize = 12.sp)
                                    }
                                }
                            }
                        } else {
                            items(filtered.chunked(2)) { rowProducts ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowProducts.forEach { product ->
                                        Card(
                                            Modifier.weight(1f)
                                                .clickable {
                                                    selectedProduct = product
                                                    onProductViewed(product)
                                                    onTab("Product Details")
                                                },
                                            shape = RoundedCornerShape(20.dp),
                                            colors = CardDefaults.cardColors(containerColor = Color.White),
                                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                                        ) {
                                            Column(
                                                Modifier.fillMaxWidth().padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Box(
                                                    Modifier.fillMaxWidth().height(132.dp)
                                                        .background(LightGreen, RoundedCornerShape(14.dp)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (product.imageUrl.isNotBlank()) {
                                                        AsyncImage(
                                                            model = product.imageUrl,
                                                            contentDescription = product.name,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    } else {
                                                        Icon(Icons.Default.ShoppingBag, null, tint = DeepGreen, modifier = Modifier.size(38.dp))
                                                    }
                                                }
                                                Text(
                                                    product.category.ifBlank { "Nixero collection" }.uppercase(),
                                                    color = FreshGreen,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = 0.5.sp,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    product.name,
                                                    color = DeepGreen,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    maxLines = 2,
                                                    minLines = 2
                                                )
                                                Text("Rs. ${product.price}", color = Color(0xFF26332A), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                                Text(
                                                    if (product.stock > 0) "In stock: ${product.stock}" else "Out of stock",
                                                    color = if (product.stock > 0) FreshGreen else Color.Red,
                                                    fontSize = 10.sp
                                                )
                                                Row(
                                                    Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    IconButton(onClick = {
                                                        val user = firebaseAuth.currentUser
                                                        if (user == null) {
                                                            wishlistFeedback = "Wishlist save karne ke liye pehle login karein."
                                                        } else {
                                                            firestore.collection("wishlists")
                                                                .document(user.uid)
                                                                .collection("items")
                                                                .document(product.id)
                                                                .set(
                                                                    hashMapOf(
                                                                        "productId" to product.id,
                                                                        "name" to product.name,
                                                                        "price" to product.price,
                                                                        "category" to product.category,
                                                                        "savedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                                                                    )
                                                                )
                                                                .addOnSuccessListener {
                                                                    wishlistFeedback = "${product.name} wishlist mein save ho gaya."
                                                                }
                                                                .addOnFailureListener {
                                                                    wishlistFeedback = "Wishlist save nahi hui. Firebase rules publish/check karein."
                                                                }
                                                        }
                                                    }) {
                                                        Icon(Icons.Default.FavoriteBorder, "Add to wishlist", tint = DeepGreen)
                                                    }
                                                    IconButton(onClick = { if (!product.id.startsWith("demo-")) onAddCart(product) }, enabled = product.stock > 0 && !product.id.startsWith("demo-")) {
                                                        Icon(Icons.Default.AddShoppingCart, "Add to cart", tint = if (product.stock > 0 && !product.id.startsWith("demo-")) DeepGreen else Color.Gray)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (rowProducts.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        item { Spacer(Modifier.height(8.dp)) }
                    }
                }
            }
        }
    }
}


@Composable
fun NixeroMallScreen(
    products: List<ShopProduct>,
    onOpenProduct: (ShopProduct) -> Unit,
    onAddCart: (ShopProduct) -> Unit
) {
    val brandCollections = listOf(
        "Nixero Tech" to "Tech & Gadgets",
        "Nixero Style" to "Fashion Studio",
        "Nixero Home" to "Home & Decor",
        "Nixero Care" to "Beauty & Care"
    )
    val mallProducts = products.filter { !it.id.startsWith("demo-") && !it.source.contains("daraz", ignoreCase = true) }
    val shownProducts = if (mallProducts.isNotEmpty()) mallProducts else products

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFFF7F4FB)).padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 18.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF260044)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFB000F5))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("NIXERO MALL", color = NixeroLime, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                        Text("Explore brand collections", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 27.sp)
                        Text("Discover products from Nixero store listings.", color = Color(0xFFE9DFFF), fontSize = 11.sp)
                    }
                    Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF7B35D7)) {
                        Text("N", modifier = Modifier.padding(horizontal = 17.dp, vertical = 12.dp), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Brand Collections", color = Color(0xFF21172B), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Explore", color = DeepGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                brandCollections.forEach { (brand, category) ->
                    Card(
                        modifier = Modifier.width(145.dp).clickable {
                            onOpenProduct(shownProducts.firstOrNull { it.category == category } ?: shownProducts.first())
                        },
                        shape = RoundedCornerShape(13.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.fillMaxWidth().height(78.dp).background(LightGreen, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(brand.substringAfter("Nixero "), color = DeepGreen, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(brand, color = Color(0xFF21172B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("View collection", color = NixeroMuted, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
        item {
            Text("Just For You", color = Color(0xFF21172B), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Text("Products available in Nixero store", color = NixeroMuted, fontSize = 11.sp)
        }
        items(shownProducts.chunked(2)) { rowProducts ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowProducts.forEach { product ->
                    Card(
                        modifier = Modifier.weight(1f).clickable { onOpenProduct(product) },
                        shape = RoundedCornerShape(13.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(
                                Modifier.fillMaxWidth().height(138.dp).background(Color(0xFFF2EFF5), RoundedCornerShape(9.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (product.imageUrl.isNotBlank()) {
                                    AsyncImage(model = product.imageUrl, contentDescription = product.name, modifier = Modifier.fillMaxSize())
                                } else {
                                    Icon(Icons.Default.ShoppingBag, null, tint = DeepGreen, modifier = Modifier.size(38.dp))
                                }
                            }
                            Text(product.category, color = NixeroMuted, fontSize = 9.sp, maxLines = 1)
                            Text(product.name, color = Color(0xFF21172B), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, minLines = 2)
                            Text("Rs. ${"%.0f".format(product.price)}", color = Color(0xFFD4145A), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                            Text(if (product.stock > 0) "In stock" else "Out of stock", color = if (product.stock > 0) FreshGreen else Color.Red, fontSize = 10.sp)
                            OutlinedButton(
                                onClick = { if (!product.id.startsWith("demo-")) onAddCart(product) },
                                enabled = product.stock > 0 && !product.id.startsWith("demo-"),
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 5.dp, vertical = 3.dp)
                            ) { Text("Add to Cart", fontSize = 10.sp) }
                        }
                    }
                }
                if (rowProducts.size == 1) Spacer(Modifier.weight(1f))
            }
        }



    }
}

@Composable
fun SellerCenterScreen() {
    val user = FirebaseAuth.getInstance().currentUser
    val db = remember { FirebaseFirestore.getInstance() }
    var shopName by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Not applied") }
    var feedback by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var productName by remember { mutableStateOf("") }
    var productPrice by remember { mutableStateOf("") }
    var productCategory by remember { mutableStateOf("Tech & Gadgets") }
    var productStock by remember { mutableStateOf("10") }
    var productImageUrl by remember { mutableStateOf("") }
    var sellerProducts by remember { mutableStateOf(listOf<ShopProduct>()) }
    var sellerOrders by remember { mutableStateOf(listOf<SellerOrder>()) }
    var sellerOrdersError by remember { mutableStateOf("") }
    var sellerOrderActionIds by remember { mutableStateOf(setOf<String>()) }
    var sellerProductsLoading by remember { mutableStateOf(user != null) }
    var sellerProductsError by remember { mutableStateOf("") }
    var sellerStockDrafts by remember { mutableStateOf(mapOf<String, String>()) }
    var sellerPriceDrafts by remember { mutableStateOf(mapOf<String, String>()) }
    var savingProductIds by remember { mutableStateOf(setOf<String>()) }
    var deletingProductId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(user?.uid) {
        val uid = user?.uid
        if (uid == null) onDispose { }
        else {
            val appListener = db.collection("sellerApplications").document(uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) feedback = "Unable to load seller status. Please try again."
                    else if (snapshot != null && snapshot.exists()) {
                        status = snapshot.getString("status") ?: "Pending"
                        shopName = snapshot.getString("shopName") ?: shopName
                        contactPhone = snapshot.getString("contactPhone") ?: contactPhone
                        city = snapshot.getString("city") ?: city
                        description = snapshot.getString("description") ?: description
                    }
                }
            val ordersListener = db.collection("sellerOrders").document(uid).collection("orders")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) sellerOrdersError = "Orders load nahi ho sake. Please check connection and Firestore rules."
                    else if (snapshot != null) {
                        sellerOrdersError = ""
                        sellerOrders = snapshot.documents.map { doc ->
                            val ownItems = (doc.get("items") as? List<*>)?.mapNotNull { raw ->
                                val item = raw as? Map<*, *> ?: return@mapNotNull null
                                "${item["name"] ?: "Product"} × ${item["quantity"] ?: 1}"
                            }.orEmpty()
                            SellerOrder(doc.id, doc.getString("customerName") ?: "Customer", doc.getString("phone") ?: "", doc.getString("address") ?: "", ownItems.joinToString(", "), doc.get("total")?.toString() ?: "0", doc.getString("status") ?: "Pending")
                        }.sortedByDescending { it.id }
                    }
                }
            val productsListener = db.collection("products").whereEqualTo("sellerId", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        sellerProductsError = "Products load nahi ho sake. Connection check karke dobara try karein."
                        sellerProductsLoading = false
                    } else if (snapshot != null) {
                        sellerProductsError = ""
                        sellerProducts = snapshot.documents.mapNotNull { doc ->
                            val name = doc.getString("name") ?: return@mapNotNull null
                            val price = (doc.get("price") as? Number)?.toDouble()?.takeIf { it.isFinite() && it > 0.0 } ?: return@mapNotNull null
                            val stock = (doc.getLong("stock") ?: 0L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
                            ShopProduct(doc.id, name, price, doc.getString("category") ?: "", stock, doc.getString("imageUrl") ?: "")
                        }
                        sellerProductsLoading = false
                    }
                }
            onDispose { appListener.remove(); productsListener.remove(); ordersListener.remove() }
        }
    }

    if (deletingProductId != null) {
        AlertDialog(
            onDismissRequest = { deletingProductId = null },
            title = { Text("Delete product?") },
            text = { Text("This product will be removed from your shop. This action cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    val id = deletingProductId ?: return@TextButton
                    deletingProductId = null
                    db.collection("products").document(id).delete()
                        .addOnSuccessListener { feedback = "Product delete ho gaya." }
                        .addOnFailureListener { feedback = "Delete failed: " + (it.localizedMessage ?: "Please try again.") }
                }) { Text("Delete", color = Color.Red) }
            },
            dismissButton = { TextButton(onClick = { deletingProductId = null }) { Text("Cancel") } }
        )
    }

    LazyColumn(
        Modifier.fillMaxSize().background(NixeroIvory).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("NEXORA SELLER CENTER", color = DeepGreen, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
            Text("Manage your shop and products.", color = NixeroMuted)
        }
        item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = DeepGreen)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(shopName.ifBlank { "Your Nexora Shop" }, color = NixeroLime, fontWeight = FontWeight.Bold)
                    Text("Application: $status", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Your products: ${sellerProducts.size}", color = Color.White)
            Text("Your orders: ${sellerOrders.size}", color = Color.White)
                }
            }
        }
        if (status == "Approved") {
            item {
                Text("My Orders", color = DeepGreen, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                if (sellerOrdersError.isNotBlank()) Text(sellerOrdersError, color = Color.Red, fontSize = 12.sp)
                if (sellerOrders.isEmpty() && sellerOrdersError.isBlank()) Text("Abhi aap ke products ka koi order nahi hai.", color = NixeroMuted, fontSize = 12.sp)
            }
            items(sellerOrders, key = { "seller-order-${it.id}" }) { order ->
                val nextStatuses = when (order.status) {
                    "Pending" -> listOf("Confirmed", "Cancelled")
                    "Confirmed" -> listOf("Processing", "Cancelled")
                    "Processing" -> listOf("Shipped", "Cancelled")
                    "Shipped" -> listOf("Out for Delivery")
                    "Out for Delivery" -> listOf("Delivered")
                    else -> emptyList()
                }
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Order #${order.id.takeLast(8)}", color = DeepGreen, fontWeight = FontWeight.Bold)
                        Text(order.itemsSummary, color = NixeroMuted, fontSize = 12.sp)
                        Text("Customer: ${order.customerName} · ${order.phone}", color = Color.DarkGray, fontSize = 12.sp)
                        Text("Delivery: ${order.address}", color = Color.DarkGray, fontSize = 12.sp)
                        Text("Order total: Rs. ${order.total} · Your status: ${order.status}", color = DeepGreen, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        if (nextStatuses.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            nextStatuses.forEach { next ->
                                OutlinedButton(enabled = order.id !in sellerOrderActionIds, modifier = Modifier.weight(1f), onClick = {
                                    val uid = user?.uid ?: return@OutlinedButton
                                    sellerOrderActionIds = sellerOrderActionIds + order.id
                                    db.collection("sellerOrders").document(uid).collection("orders").document(order.id).update("status", next)
                                        .addOnSuccessListener { sellerOrderActionIds = sellerOrderActionIds - order.id; feedback = "Order status updated to $next." }
                                        .addOnFailureListener { sellerOrderActionIds = sellerOrderActionIds - order.id; feedback = "Order update failed: ${it.localizedMessage ?: "Please try again."}" }
                                }) { Text(next) }
                            }
                        }
                    }
                }
            }
            item {
                Text("Add New Product", color = DeepGreen, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                OutlinedTextField(productName, { productName = it.take(100) }, label = { Text("Product name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(productPrice, { productPrice = it.filter { c -> c.isDigit() || c == '.' }.take(12) }, label = { Text("Price (Rs.)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(productCategory, { productCategory = it.take(80) }, label = { Text("Category") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(productStock, { productStock = it.filter(Char::isDigit).take(8) }, label = { Text("Stock quantity") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(productImageUrl, { productImageUrl = it.take(1000) }, label = { Text("Product image URL (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                Button(
                    enabled = !submitting,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val price = productPrice.toDoubleOrNull()
                        val stock = productStock.toIntOrNull()
                        if (user == null) feedback = "Please login."
                        else if (productName.trim().length !in 2..100 || price == null || !price.isFinite() || price <= 0.0 || price > 100000000.0 || stock == null || stock !in 0..10000000 || productCategory.trim().length !in 2..80) {
                            feedback = "Name (2–100), category (2–80), valid price and stock (0–10,000,000) enter karein."
                        } else {
                            val image = productImageUrl.trim()
                            if (image.length > 1000 || (image.isNotEmpty() && (!image.startsWith("https://", true) || android.net.Uri.parse(image).host.isNullOrBlank()))) {
                                feedback = "Image URL valid HTTPS link hona chahiye (maximum 1000 characters)."
                                return@Button
                            }
                            submitting = true
                            val data = hashMapOf<String, Any>(
                                "name" to productName.trim(), "price" to price,
                                "category" to productCategory.trim(), "stock" to stock,
                                "imageUrl" to image,
                                "sellerId" to user.uid, "shopName" to shopName,
                                "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                            )
                            db.collection("products").add(data)
                                .addOnSuccessListener {
                                    submitting = false; productName = ""; productPrice = ""; productImageUrl = ""
                                    feedback = "Product added successfully."
                                }
                                .addOnFailureListener { submitting = false; feedback = "Couldn't add product: ${it.localizedMessage}" }
                        }
                    }
                ) { Text(if (submitting) "Saving..." else "Add Product") }
            }
            item {
                Text("My Products", color = DeepGreen, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            }
            if (sellerProductsLoading) {
                item { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp); Text("Loading your products...", color = NixeroMuted) } }
            } else if (sellerProductsError.isNotBlank()) {
                item { Text(sellerProductsError, color = Color.Red, fontSize = 12.sp) }
            } else if (sellerProducts.isEmpty()) {
                item { Text("Abhi aap ne koi product add nahi kiya.", color = NixeroMuted, fontSize = 13.sp) }
            }
            items(sellerProducts, key = { it.id }) { product ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (product.imageUrl.isNotBlank()) {
                            AsyncImage(model = product.imageUrl, contentDescription = product.name, modifier = Modifier.fillMaxWidth().height(150.dp))
                        }
                        Text(product.name, fontWeight = FontWeight.Bold, color = DeepGreen)
                        Text(product.category, color = NixeroMuted, fontSize = 12.sp)
                        OutlinedTextField(
                            value = sellerPriceDrafts[product.id] ?: product.price.toString(),
                            onValueChange = { value -> sellerPriceDrafts = sellerPriceDrafts + (product.id to value.filter { c -> c.isDigit() || c == '.' }.take(12)) },
                            label = { Text("Selling price (Rs.)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        OutlinedTextField(
                            value = sellerStockDrafts[product.id] ?: product.stock.toString(),
                            onValueChange = { value -> sellerStockDrafts = sellerStockDrafts + (product.id to value.filter(Char::isDigit).take(8)) },
                            label = { Text("Available stock") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                enabled = product.id !in savingProductIds,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val price = (sellerPriceDrafts[product.id] ?: product.price.toString()).toDoubleOrNull()
                                    val stock = (sellerStockDrafts[product.id] ?: product.stock.toString()).toIntOrNull()
                                    if (price == null || !price.isFinite() || price <= 0 || price > 100000000 || stock == null || stock !in 0..10000000) {
                                        feedback = "Valid price aur stock quantity enter karein."
                                    } else {
                                        savingProductIds = savingProductIds + product.id
                                        db.collection("products").document(product.id)
                                            .update(mapOf("price" to price, "stock" to stock))
                                            .addOnSuccessListener {
                                                savingProductIds = savingProductIds - product.id
                                                sellerPriceDrafts = sellerPriceDrafts - product.id
                                                sellerStockDrafts = sellerStockDrafts - product.id
                                                feedback = "Price aur stock update ho gaye."
                                            }
                                            .addOnFailureListener {
                                                savingProductIds = savingProductIds - product.id
                                                feedback = "Update failed: " + (it.localizedMessage ?: "Please try again.")
                                            }
                                    }
                                }
                            ) { Text(if (product.id in savingProductIds) "Saving..." else "Save changes") }
                            TextButton(enabled = product.id !in savingProductIds, onClick = { deletingProductId = product.id }) { Text("Delete", color = Color.Red) }
                        }
                    }
                }
            }
        } else {
            item {
                Text("Seller Application", color = DeepGreen, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                OutlinedTextField(shopName, { shopName = it.take(100) }, label = { Text("Shop name") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = status == "Not applied" || status == "Rejected")
                OutlinedTextField(contactPhone, { contactPhone = it.take(30) }, label = { Text("Contact phone") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), enabled = status == "Not applied" || status == "Rejected")
                OutlinedTextField(city, { city = it.take(80) }, label = { Text("City") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = status == "Not applied" || status == "Rejected")
                OutlinedTextField(description, { description = it.take(500) }, label = { Text("What will you sell?") }, modifier = Modifier.fillMaxWidth(), minLines = 3, enabled = status == "Not applied" || status == "Rejected")
                Button(
                    enabled = !submitting && (status == "Not applied" || status == "Rejected"),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val current = user
                        if (current == null) feedback = "Seller application ke liye login zaroori hai."
                        else if (shopName.trim().length < 2 || contactPhone.filter { it.isDigit() }.length !in 7..15 || city.trim().length < 2 || description.trim().length < 10) feedback = "Please enter a shop name, valid phone number, city, and a description of at least 10 characters."
                        else {
                            submitting = true
                            val application = hashMapOf<String, Any>(
                                "userId" to current.uid, "email" to (current.email ?: ""),
                                "shopName" to shopName.trim(), "contactPhone" to contactPhone.trim(),
                                "city" to city.trim(), "description" to description.trim(),
                                "status" to "Pending", "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                            )
                            db.collection("sellerApplications").document(current.uid).set(application)
                                .addOnSuccessListener { submitting = false; status = "Pending"; feedback = "Your application has been submitted and is awaiting admin approval." }
                                .addOnFailureListener { submitting = false; feedback = "Submission failed: ${it.localizedMessage}" }
                        }
                    }
                ) { Text(if (submitting) "Submitting..." else "Apply to become a seller") }
            }
        }
        item { if (feedback.isNotBlank()) Text(feedback, color = if (feedback.contains("successfully") || feedback.contains("submitted") || feedback.contains("ho gaya")) DeepGreen else Color.Red, fontSize = 12.sp) }
    }
}


@Composable
fun MarketplaceAccountShortcut(label: String, icon: ImageVector, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(66.dp).clickable(onClick = onClick).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            Modifier.size(43.dp).background(Color(0xFFFF6A16), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(25.dp))
        }
        Text(label, fontSize = 10.sp, color = Color(0xFF252525), maxLines = 2, lineHeight = 12.sp)
    }
}

@Composable
fun AccountShortcut(label: String, icon: ImageVector, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clickable(onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = DeepGreen, modifier = Modifier.size(25.dp))
        Text(label, fontSize = 10.sp, color = DeepGreen)
    }
}

@Composable
fun AccountMenuRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = DeepGreen)
        Spacer(Modifier.width(14.dp))
        Text(label, modifier = Modifier.weight(1f), color = Color(0xFF26332A))
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.Gray)
    }
    HorizontalDivider(color = LightGreen)
}

@Composable
fun CustomerMessagesScreen(onLogin: () -> Unit, onTab: (String) -> Unit) {
    val user = FirebaseAuth.getInstance().currentUser
    val db = remember { FirebaseFirestore.getInstance() }
    var draft by remember { mutableStateOf("") }
    var messages by remember { mutableStateOf(listOf<SupportMessage>()) }
    var feedback by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var loadingMessages by remember { mutableStateOf(user != null) }
    var selectedSection by remember { mutableStateOf("Promos") }

    DisposableEffect(user?.uid) {
        val uid = user?.uid
        if (uid == null) {
            loadingMessages = false
            onDispose { }
        } else {
            loadingMessages = true
            feedback = ""
            messages = emptyList()
            val registration = db.collection("messages")
                .whereEqualTo("userId", uid)
                .addSnapshotListener { snapshot, error ->
                    loadingMessages = false
                    if (error != null) feedback = "Messages load nahi huay. Internet aur Firebase rules check karein."
                    else if (snapshot != null) {
                        messages = snapshot.documents.map { doc ->
                            SupportMessage(
                                id = doc.id,
                                userId = doc.getString("userId") ?: "",
                                userEmail = doc.getString("userEmail") ?: "",
                                text = doc.getString("text") ?: "",
                                sender = doc.getString("sender") ?: "customer",
                                createdAt = doc.getTimestamp("createdAt")?.toDate()?.toString() ?: ""
                            )
                        }.sortedBy { it.createdAt }
                        feedback = ""
                    }
                }
            onDispose { registration.remove() }
        }
    }

    // Promo section is intentionally empty until the owner adds real promotions.

    Column(Modifier.fillMaxSize().background(Color(0xFFF6F4F8))) {
        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Messages", color = Color(0xFF24202A), fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            TextButton(onClick = { selectedSection = "Chats" }) {
                Icon(Icons.Default.Chat, null, tint = DeepGreen, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text("Open chats", color = DeepGreen, fontSize = 11.sp)
            }
        }
        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 7.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            listOf(
                Triple("Chats", Icons.Default.Chat, messages.size.coerceAtMost(99)),
                Triple("Orders", Icons.Default.Inventory2, 0),
                Triple("Alerts", Icons.Default.NotificationsActive, 0),
                Triple("Promos", Icons.Default.Campaign, 0)
            ).forEach { (label, icon, count) ->
                Column(
                    Modifier.weight(1f).clickable {
                        if (label == "Orders") onTab("Orders") else selectedSection = label
                    },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Box(
                            Modifier.size(48.dp).background(
                                when (label) {
                                    "Chats" -> Color(0xFF12A989)
                                    "Orders" -> Color(0xFF2868D7)
                                    "Alerts" -> Color(0xFFE29A08)
                                    else -> Color(0xFFE83D78)
                                }, RoundedCornerShape(50)
                            ),
                            contentAlignment = Alignment.Center
                        ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(25.dp)) }
                        if (count > 0) {
                            Box(Modifier.size(17.dp).background(Color.Red, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                                Text(count.toString(), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(label, color = if (selectedSection == label) DeepGreen else Color(0xFF45404A), fontSize = 12.sp, fontWeight = if (selectedSection == label) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        when (selectedSection) {
            "Promos" -> Column(
                Modifier.fillMaxSize().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.Campaign, null, tint = DeepGreen, modifier = Modifier.size(46.dp))
                Spacer(Modifier.height(10.dp))
                Text("Promos", color = DeepGreen, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("No promotions are available yet.", color = NixeroMuted, fontSize = 13.sp)
            }
            "Chats" -> {
                if (user == null) {
                    Column(Modifier.fillMaxSize().padding(18.dp)) {
                        Text("Sign in to message Nixero Support.", color = DeepGreen, fontWeight = FontWeight.SemiBold)
                        Text("Products, orders aur delivery ke bare mein pooch sakte hain.", color = NixeroMuted, fontSize = 13.sp)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onLogin, modifier = Modifier.fillMaxWidth()) { Text("Login to start chat") }
                    }
                } else {
                    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
                        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            if (loadingMessages) item {
                                Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Loading messages...", color = NixeroMuted, fontSize = 12.sp)
                                }
                            } else if (feedback.startsWith("Messages load")) item {
                                Text(feedback, color = Color.Red, fontSize = 12.sp)
                            } else if (messages.isEmpty()) item { Text("No chats yet. Send your first message to Nixero Support.", color = NixeroMuted, fontSize = 13.sp) }
                            items(messages) { message ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.sender == "customer") Arrangement.End else Arrangement.Start) {
                                    Card(colors = CardDefaults.cardColors(containerColor = if (message.sender == "customer") LightGreen else Color.White)) {
                                        Column(Modifier.padding(10.dp)) {
                                            Text(if (message.sender == "customer") "You" else "Nixero Support", color = DeepGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            Text(message.text, color = Color(0xFF26332A))
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = draft, onValueChange = { draft = it.take(1000); if (feedback.isNotBlank()) feedback = "" },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Message Nixero admin...") },
                            trailingIcon = {
                                IconButton(enabled = !sending && draft.trim().isNotEmpty(), onClick = {
                                    val textToSend = draft.trim()
                                    sending = true
                                    db.collection("messages").add(hashMapOf(
                                        "userId" to user.uid,
                                        "userEmail" to (user.email ?: ""),
                                        "text" to textToSend,
                                        "sender" to "customer",
                                        "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                                    )).addOnSuccessListener {
                                        draft = ""; feedback = "Your message has been sent."; sending = false
                                    }.addOnFailureListener {
                                        feedback = "Message couldn't be sent. Please try again."; sending = false
                                    }
                                }) { Icon(Icons.Default.Send, "Send", tint = DeepGreen) }
                            }
                        )
                        if (feedback.isNotBlank()) Text(feedback, color = if (feedback.contains("couldn't", true) || feedback.contains("load nahi", true)) Color.Red else FreshGreen, fontSize = 12.sp)
                    }
                }
            }
            else -> LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
                item {
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(16.dp)) {
                            Icon(if (selectedSection == "Alerts") Icons.Default.NotificationsActive else Icons.Default.Inventory2, null, tint = DeepGreen, modifier = Modifier.size(32.dp))
                            Text(if (selectedSection == "Alerts") "Nixero Alerts" else "Your Orders", color = DeepGreen, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text(
                                if (selectedSection == "Alerts") "View your order status and store updates here."
                                else "Apne orders aur unki delivery progress dekhne ke liye Orders kholein.",
                                color = NixeroMuted, fontSize = 13.sp
                            )
                            Button(onClick = { onTab("Orders") }, modifier = Modifier.fillMaxWidth()) { Text("View Orders") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerWishlistScreen(products: List<ShopProduct>, onAddCart: (ShopProduct) -> Unit) {
    val user = FirebaseAuth.getInstance().currentUser
    val db = remember { FirebaseFirestore.getInstance() }
    var savedIds by remember { mutableStateOf(setOf<String>()) }
    var status by remember { mutableStateOf("") }
    var loadingWishlist by remember { mutableStateOf(user != null) }

    DisposableEffect(user?.uid) {
        val uid = user?.uid
        if (uid == null) {
            loadingWishlist = false
            onDispose { }
        } else {
            loadingWishlist = true
            status = ""
            val registration = db.collection("wishlists").document(uid).collection("items")
                .addSnapshotListener { snapshot, error ->
                    loadingWishlist = false
                    if (error != null) {
                        status = "Wishlist load nahi hui. Internet aur Firebase rules check karein."
                    } else if (snapshot != null) {
                        savedIds = snapshot.documents.map { it.id }.toSet()
                        status = ""
                    }
                }
            onDispose { registration.remove() }
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("My Wishlist", fontSize = 24.sp, color = DeepGreen, fontWeight = FontWeight.Bold)
        if (user == null) {
            Text("Please log in to use your wishlist.")
        } else if (loadingWishlist) {
            Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            Text("Loading your saved items...", color = NixeroMuted, fontSize = 12.sp)
        } else if (status.isNotBlank()) {
            Text(status, color = Color.Red, fontSize = 12.sp)
        } else {
            val saved = products.filter { savedIds.contains(it.id) }
            if (saved.isEmpty()) {
                Text("Your wishlist is empty.")
            } else {
                LazyColumn {
                    items(saved) { product ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(product.name, color = DeepGreen, fontWeight = FontWeight.Bold)
                                    Text("Rs. ${product.price}")
                                }
                                TextButton(onClick = { onAddCart(product) }, enabled = product.stock > 0 && !product.id.startsWith("demo-")) { Text(if (product.stock > 0 && !product.id.startsWith("demo-")) "Add to Cart" else "Unavailable") }
                                IconButton(onClick = {
                                    db.collection("wishlists").document(user.uid).collection("items").document(product.id).delete()
                                        .addOnSuccessListener { status = "Item wishlist se remove ho gaya." }
                                        .addOnFailureListener { status = "Item remove nahi hua. Dobara try karein." }
                                }) { Icon(Icons.Default.Delete, "Remove", tint = Color.Red) }
                            }
                        }
                    }
                }
            }
            if (status.isNotBlank()) Text(status, color = NixeroMuted, fontSize = 12.sp)
        }
    }
}

@Composable
fun CustomerProfileScreen() {
    val user = FirebaseAuth.getInstance().currentUser
    val db = remember { FirebaseFirestore.getInstance() }
    var name by remember { mutableStateOf(user?.displayName ?: "") }
    var phone by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var loadingProfile by remember { mutableStateOf(user != null) }

    LaunchedEffect(user?.uid) {
        if (user != null) {
            db.collection("customers").document(user.uid).get()
                .addOnSuccessListener { doc ->
                    name = doc.getString("name") ?: user.displayName ?: ""
                    phone = doc.getString("phone") ?: ""
                    loadingProfile = false
                }
                .addOnFailureListener {
                    loadingProfile = false
                    message = "Profile load nahi ho saka. Internet check karke dobara try karein."
                }
        } else loadingProfile = false
    }

    LazyColumn(Modifier.fillMaxSize().background(NixeroIvory).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("My Profile", fontSize = 25.sp, color = DeepGreen, fontWeight = FontWeight.Bold)
            Text("Manage your NEXORA customer details", color = NixeroMuted, fontSize = 12.sp)
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = DeepGreen)) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(62.dp).background(Color(0xFF7B35D7), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(38.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("NEXORA MEMBER", color = NixeroLime, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                        Text(name.ifBlank { "NEXORA Customer" }, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(user?.email ?: "Customer account", color = Color(0xFFE8DDF8), fontSize = 12.sp)
                    }
                }
            }
        }
        item {
            Text("Personal information", color = DeepGreen, fontWeight = FontWeight.Bold)
            if (user == null) Text("Profile manage karne ke liye pehle login karein.", color = NixeroMuted)
            if (loadingProfile) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("Loading profile...", color = NixeroMuted, fontSize = 12.sp)
                }
            }
            OutlinedTextField(name, { name = it.take(80) }, label = { Text("Full name") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = user != null && !loadingProfile)
            OutlinedTextField(value = user?.email ?: "", onValueChange = {}, label = { Text("Email") }, modifier = Modifier.fillMaxWidth(), enabled = false, singleLine = true)
            OutlinedTextField(phone, { phone = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' || ch == '-' }.take(20) }, label = { Text("Phone number") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, enabled = user != null && !loadingProfile)
            Button(enabled = user != null && !saving && !loadingProfile, onClick = {
                if (name.trim().length !in 2..80) message = "Full name 2 se 80 characters ke darmiyan hona chahiye."
                else {
                    saving = true
                    val currentUser = user!!
                    db.collection("customers").document(currentUser.uid).set(
                        hashMapOf("name" to name.trim(), "email" to (currentUser.email ?: ""), "phone" to phone.trim()),
                        com.google.firebase.firestore.SetOptions.merge()
                    ).addOnSuccessListener {
                        currentUser.updateProfile(com.google.firebase.auth.userProfileChangeRequest { displayName = name.trim() })
                            .addOnCompleteListener { result ->
                                saving = false
                                message = if (result.isSuccessful) "Profile successfully save ho gaya." else "Details save ho gayin, lekin account display name update nahi hua."
                            }
                    }.addOnFailureListener { error -> saving = false; message = "Profile save nahi hua: ${error.localizedMessage ?: "Dobara try karein."}" }
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(if (saving) "Saving..." else "Save Profile") }
            if (message.isNotBlank()) Text(message, color = if (message.contains("nahi")) Color(0xFFB3261E) else FreshGreen)
        }
        item {
            Text("Orders, wishlist, address book, vouchers, payment details aur support Account tab mein milenge.", color = NixeroMuted, fontSize = 13.sp)
        }
    }
}

@Composable
fun CustomerAddressScreen() {
    val user = FirebaseAuth.getInstance().currentUser
    val db = remember { FirebaseFirestore.getInstance() }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(user != null) }

    LaunchedEffect(user?.uid) {
        if (user != null) {
            db.collection("customers").document(user.uid).get()
                .addOnSuccessListener { doc ->
                    name = doc.getString("name") ?: user.displayName ?: ""
                    phone = doc.getString("phone") ?: ""
                    address = doc.getString("address") ?: ""
                    loading = false
                }
                .addOnFailureListener {
                    loading = false
                    message = "Saved address load nahi ho saka. Dobara try karein."
                }
        } else loading = false
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Address Book", fontSize = 24.sp, color = DeepGreen, fontWeight = FontWeight.Bold)
        Text("Delivery details sirf yahan save karein; checkout par bhi address confirm kar sakte hain.", color = NixeroMuted, fontSize = 12.sp)
        if (user == null) Text("Please log in to save a delivery address.")
        else {
            if (loading) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("Loading saved address...", color = NixeroMuted, fontSize = 12.sp)
                }
            }
            OutlinedTextField(name, { name = it.take(80) }, label = { Text("Full name") }, modifier = Modifier.fillMaxWidth(), enabled = !loading, singleLine = true)
            OutlinedTextField(phone, { phone = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' || ch == '-' }.take(20) }, label = { Text("Phone") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), enabled = !loading, singleLine = true)
            OutlinedTextField(address, { address = it.take(300) }, label = { Text("Complete address") }, modifier = Modifier.fillMaxWidth(), minLines = 3, enabled = !loading)
            Button(enabled = !saving && !loading, onClick = {
                when {
                    name.trim().length !in 2..80 -> message = "Name 2 se 80 characters ka hona chahiye."
                    phone.count { it.isDigit() } !in 7..15 -> message = "Phone number 7 se 15 digits ka hona chahiye."
                    address.trim().length !in 8..300 -> message = "Complete address 8 se 300 characters ka hona chahiye."
                    else -> {
                        saving = true
                        db.collection("customers").document(user.uid).set(hashMapOf(
                            "name" to name.trim(), "email" to (user.email ?: ""),
                            "phone" to phone.trim(), "address" to address.trim()
                        ), com.google.firebase.firestore.SetOptions.merge())
                            .addOnSuccessListener { message = "Delivery address successfully save ho gaya."; saving = false }
                            .addOnFailureListener { message = "Address save nahi hua. Dobara try karein."; saving = false }
                    }
                }
            }) { Text(if (saving) "Saving..." else "Save Address") }
            if (message.isNotBlank()) Text(message, color = if (message.contains("nahi") || message.contains("load nahi")) Color(0xFFB3261E) else FreshGreen)
        }
    }
}

@Composable
fun CustomerVouchersScreen() {
    val db = remember { FirebaseFirestore.getInstance() }
    val user = FirebaseAuth.getInstance().currentUser
    val context = LocalContext.current
    var vouchers by remember { mutableStateOf(listOf<Triple<String, String, String>>()) }
    var message by remember { mutableStateOf("") }
    var loadingOffers by remember { mutableStateOf(true) }
    var selectedTab by remember { mutableStateOf("Vouchers") }
    val inviteCode = user?.uid?.take(8)?.uppercase() ?: "LOGIN-TO-GET-CODE"

    DisposableEffect(Unit) {
        loadingOffers = true
        val registration = db.collection("offers").addSnapshotListener { snapshot, error ->
            loadingOffers = false
            if (error != null) {
                message = "Offers load nahi huay. Internet aur Firebase rules check karein."
            } else if (snapshot != null) {
                vouchers = snapshot.documents.map { doc ->
                    val title = doc.getString("title") ?: doc.getString("name") ?: "Nixero Offer"
                    val code = doc.getString("code") ?: ""
                    val detail = doc.getString("description") ?: doc.getString("discount") ?: "Offer details seller se confirm karein."
                    Triple(title, code, detail)
                }
                message = ""
            }
        }
        onDispose { registration.remove() }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFFF7F3FF))) {
        Column(Modifier.fillMaxWidth().background(DeepGreen).padding(horizontal = 18.dp, vertical = 20.dp)) {
            Text("NEXORA REWARDS", color = NixeroLime, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
            Text("Vouchers & Rewards", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            Text("Available offers and referral information", color = Color(0xFFE8DDF8), fontSize = 12.sp)
        }
        Row(Modifier.fillMaxWidth().background(Color.White).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Vouchers", "Invite & Win").forEach { tab ->
                if (selectedTab == tab) Button(onClick = { selectedTab = tab }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Text(tab) }
                else OutlinedButton(onClick = { selectedTab = tab }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Text(tab, color = DeepGreen) }
            }
        }
        if (selectedTab == "Vouchers") {
            LazyColumn(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text("Available vouchers", color = DeepGreen, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Voucher codes are displayed here; checkout redemption is not enabled yet.", color = NixeroMuted, fontSize = 12.sp)
                }
                if (loadingOffers) item {
                    Row(Modifier.fillMaxWidth().padding(22.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Loading offers...", color = NixeroMuted)
                    }
                } else if (message.isNotBlank()) item {
                    Text(message, color = Color.Red, fontSize = 12.sp)
                } else if (vouchers.isEmpty()) item {
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.LocalOffer, null, tint = FreshGreen, modifier = Modifier.size(38.dp))
                            Text("There are no active vouchers right now.", color = NixeroMuted)
                        }
                    }
                }
                items(vouchers) { voucher ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(48.dp).background(LightGreen, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.ConfirmationNumber, null, tint = DeepGreen, modifier = Modifier.size(27.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(voucher.first, color = DeepGreen, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(voucher.third, color = NixeroMuted, fontSize = 12.sp)
                                if (voucher.second.isNotBlank()) Text("CODE: " + voucher.second, color = Color(0xFF8B35F0), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                            }
                            if (voucher.second.isNotBlank()) {
                                IconButton(onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Voucher code", voucher.second))
                                    message = "Voucher code copy ho gaya."
                                }) { Icon(Icons.Default.ContentCopy, "Copy voucher code", tint = DeepGreen) }
                            }
                        }
                    }
                }
                if (message.isNotBlank() && !loadingOffers) item { Text(message, color = NixeroMuted, fontSize = 12.sp) }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = DeepGreen)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Icon(Icons.Default.CardGiftcard, null, tint = NixeroLime, modifier = Modifier.size(46.dp))
                            Text("INVITE FRIENDS", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                            Text("Share your invite code. Referral tracking and rewards are not active yet.", color = Color(0xFFE8DDF8), fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
                item {
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Your invite code", color = DeepGreen, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(inviteCode, color = DeepGreen, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                            Text("This is a share code only; referral redemption is not configured.", color = NixeroMuted, fontSize = 12.sp)
                            Button(enabled = user != null, onClick = {
                                val shareText = "NEXORA MARKET invite code: $inviteCode"
                                val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(android.content.Intent.createChooser(sendIntent, "Invite friends"))
                            }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Share, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Share Invite Code")
                            }
                            if (user == null) Text("Please log in to get your invite code.", color = Color(0xFFB45309), fontSize = 12.sp)
                        }
                    }
                }
                item {
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Rewards status", color = DeepGreen, fontWeight = FontWeight.Bold)
                            Text("Referral verification, coin balances and reward credits are not active. No bonus or discount is currently promised.", color = NixeroMuted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerRecentlyViewedScreen(
    products: List<ShopProduct>,
    onAddCart: (ShopProduct) -> Unit
) {
    val user = FirebaseAuth.getInstance().currentUser
    val db = remember { FirebaseFirestore.getInstance() }
    var viewedIds by remember { mutableStateOf(listOf<String>()) }
    var feedback by remember { mutableStateOf("") }
    var loadingHistory by remember { mutableStateOf(user != null) }

    DisposableEffect(user?.uid) {
        val uid = user?.uid
        if (uid == null) {
            loadingHistory = false
            onDispose { }
        } else {
            loadingHistory = true
            feedback = ""
            val registration = db.collection("customerSettings").document(uid)
                .addSnapshotListener { snapshot, error ->
                    loadingHistory = false
                    if (error != null) {
                        feedback = "Recently viewed products load nahi huay. Internet aur Firebase rules check karein."
                    } else if (snapshot != null) {
                        viewedIds = (snapshot.get("recentlyViewed") as? List<*>)
                            ?.mapNotNull { (it as? Map<*, *>)?.get("id") as? String }
                            ?.distinct()
                            ?: emptyList()
                        feedback = ""
                    }
                }
            onDispose { registration.remove() }
        }
    }

    val viewedProducts = viewedIds.mapNotNull { id -> products.find { it.id == id } }.reversed()

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Recently Viewed", fontSize = 24.sp, color = DeepGreen, fontWeight = FontWeight.Bold)
        if (user == null) {
            Text("Please log in to view recently viewed products.")
        } else if (loadingHistory) {
            Row(Modifier.fillMaxWidth().padding(22.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Loading recently viewed...", color = NixeroMuted)
            }
        } else if (feedback.isNotBlank()) {
            Text(feedback, color = Color.Red, fontSize = 12.sp)
        } else if (viewedProducts.isEmpty()) {
            Text("You haven't viewed any available products yet.", color = NixeroMuted)
        } else {
            LazyColumn {
                items(viewedProducts) { product ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(product.name, color = DeepGreen, fontWeight = FontWeight.Bold)
                                Text("Rs. ${product.price}")
                            }
                            TextButton(onClick = { onAddCart(product) }, enabled = product.stock > 0 && !product.id.startsWith("demo-")) { Text("Add to Cart") }
                        }
                    }
                }
            }
        }
    }
}
@Composable
fun OwnerDashboard(
    products: List<ShopProduct>, orders: List<AdminOrder>, messages: List<SupportMessage>,
    operationMessage: String, onReplyMessage: (String, String, String) -> Unit,
    onUpdateOrder: (AdminOrder, String) -> Unit, onAdd: (String, Double, String, Int, Boolean) -> Unit,
    onUpdateStock: (ShopProduct, Int) -> Unit, onDelete: (ShopProduct) -> Unit, onLogout: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var stock by remember { mutableStateOf("10") }
    var category by remember { mutableStateOf("Tech & Gadgets") }
    var isDarazProduct by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var section by remember { mutableStateOf("Overview") }
    var stockDrafts by remember { mutableStateOf(mapOf<String, String>()) }
    var replyDrafts by remember { mutableStateOf(mapOf<String, String>()) }
    var feedback by remember { mutableStateOf("") }
    val context = LocalContext.current
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                val rows = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readLines() }
                    ?: throw IllegalStateException("Unable to read the CSV file.")
                var added = 0
                var skipped = 0
                rows.filter { it.isNotBlank() }.forEachIndexed { index, line ->
                    val cells = parseNixeroCsvLine(line)
                    val isHeader = index == 0 && (cells.firstOrNull()?.trim()?.lowercase()?.let { it in listOf("name", "product", "product name") } == true)
                    if (isHeader) return@forEachIndexed
                    val productName = cells.getOrNull(0)?.trim().orEmpty()
                    val amount = cells.getOrNull(1)?.trim()?.toDoubleOrNull()
                    val productCategory = cells.getOrNull(2)?.trim().orEmpty()
                    val quantity = cells.getOrNull(3)?.trim()?.toIntOrNull()
                    if (productName.length in 2..100 && amount != null && amount.isFinite() && amount > 0 &&
                        productCategory.length in 2..80 && quantity != null && quantity in 0..10000000) {
                        onAdd(productName, amount, productCategory, quantity, false)
                        added++
                    } else skipped++
                }
                feedback = "CSV import processed: $added products added and $skipped skipped. Check the operation message for details."
            } catch (error: Exception) {
                feedback = "CSV import failed: ${error.localizedMessage ?: "File read error"}"
            }
        }
    }
    var sellers by remember { mutableStateOf(listOf<com.google.firebase.firestore.DocumentSnapshot>()) }
    DisposableEffect(Unit) {
        val reg = FirebaseFirestore.getInstance().collection("sellerApplications").addSnapshotListener { snap, error ->
            if (error == null && snap != null) sellers = snap.documents
        }
        onDispose { reg.remove() }
    }
    val categories = listOf("Tech & Gadgets", "Fashion Studio", "Home & Decor", "Beauty & Care", "Daily Essentials", "Sports & Fitness", "Toys & Games", "Books & Stationery", "Auto Accessories", "Kids & Baby")
    val pendingSellers = sellers.count { (it.getString("status") ?: "Pending") == "Pending" }
    val openOrders = orders.count { it.status != "Delivered" }

    Column(Modifier.fillMaxSize().background(Color(0xFFF7F3FF))) {
        Column(Modifier.fillMaxWidth().background(DeepGreen).padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("NEXORA", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            Text("Admin Dashboard", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("Your marketplace, beautifully managed", color = Color(0xFFE3D4FF), fontSize = 13.sp)
            Text(OWNER_EMAIL, color = Color(0xFFE3D4FF), fontSize = 11.sp)
        }
        if (operationMessage.isNotBlank()) Text(operationMessage, Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp), color = if (operationMessage.contains("failed", true)) Color.Red else DeepGreen, fontSize = 12.sp)
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFEFE4FF))) {
                Column(Modifier.padding(14.dp)) {
                    Text("Welcome back", color = DeepGreen, fontSize = 13.sp)
                    Text("Nixero Store Owner", color = DeepGreen, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Manage products, orders and sellers from here.", color = Color(0xFF655078), fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                @Composable fun Stat(label: String, value: Int, modifier: Modifier) {
                    Card(modifier, colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(9.dp)) {
                            Text(value.toString(), color = DeepGreen, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            Text(label, color = Color.DarkGray, fontSize = 10.sp)
                        }
                    }
                }
                Stat("Products", products.size, Modifier.weight(1f))
                Stat("Orders", orders.size, Modifier.weight(1f))
                Stat("Pending sellers", pendingSellers, Modifier.weight(1f))
                Stat("Open orders", openOrders, Modifier.weight(1f))
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 7.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf("Overview", "Orders", "Products", "Sellers", "Support").forEach { tab ->
                if (section == tab) Button(onClick = { section = tab }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)) { Text(tab, fontSize = 12.sp) }
                else TextButton(onClick = { section = tab }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)) { Text(tab, color = DeepGreen, fontSize = 12.sp) }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)) {
            when (section) {
                "Overview" -> {
                    item {
                        Text("Quick Actions", color = DeepGreen, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { section = "Products" }, modifier = Modifier.weight(1f)) { Text("Add Product", fontSize = 12.sp) }
                            OutlinedButton(onClick = { section = "Orders" }, modifier = Modifier.weight(1f)) { Text("View Orders", fontSize = 12.sp) }
                        }
                        OutlinedButton(onClick = { section = "Sellers" }, modifier = Modifier.fillMaxWidth()) { Text("Review Seller Applications ($pendingSellers)") }
                        Text("Recent Orders", color = DeepGreen, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    if (orders.isEmpty()) item { Text("There are no customer orders yet.", color = Color.Gray) }
                    items(orders.take(5)) { order ->
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.padding(12.dp)) {
                                Text("Order #" + order.id.takeLast(6), color = DeepGreen, fontWeight = FontWeight.Bold)
                                Text("Rs. " + order.total + " • " + order.customerName)
                                Text("Status: " + order.status, color = FreshGreen, fontSize = 12.sp)
                                TextButton(onClick = { section = "Orders" }) { Text("Manage order") }
                            }
                        }
                    }
                }
                "Orders" -> {
                    item { Text("Customer Orders (" + orders.size + ")", color = DeepGreen, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                    if (orders.isEmpty()) item { Text("Abhi koi order nahi hai.", color = Color.Gray) }
                    items(orders) { order ->
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.padding(12.dp)) {
                                Text("Order #" + order.id.takeLast(6) + " • Rs. " + order.total, color = DeepGreen, fontWeight = FontWeight.Bold)
                                Text(order.customerName + " • " + order.phone)
                                Text(order.address, fontSize = 12.sp)
                                Text("Payment: " + order.paymentMethod + " • " + order.status, color = FreshGreen, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    when (order.status) {
                                        "Pending" -> TextButton(onClick = { onUpdateOrder(order, "Confirmed") }) { Text("Confirm") }
                                        "Confirmed" -> TextButton(onClick = { onUpdateOrder(order, "Processing") }) { Text("Process") }
                                        "Processing" -> TextButton(onClick = { onUpdateOrder(order, "Shipped") }) { Text("Ship") }
                                        "Shipped" -> TextButton(onClick = { onUpdateOrder(order, "Out for Delivery") }) { Text("Out for delivery") }
                                        "Out for Delivery" -> TextButton(onClick = { onUpdateOrder(order, "Delivered") }) { Text("Delivered") }
                                    }
                                    if (order.status in listOf("Pending", "Confirmed", "Processing")) {
                                        TextButton(onClick = { onUpdateOrder(order, "Cancelled") }) { Text("Cancel", color = Color.Red) }
                                    }
                                }
                            }
                        }
                    }
                }
                "Sellers" -> {
                    item { Text("Seller Applications (" + sellers.size + ")", color = DeepGreen, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                    if (sellers.isEmpty()) item { Text("There are no seller applications yet.", color = Color.Gray) }
                    items(sellers) { app ->
                        val shop = app.getString("shopName") ?: "New shop"
                        val email = app.getString("email") ?: "No email"
                        val status = app.getString("status") ?: "Pending"
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.padding(12.dp)) {
                                Text(shop, color = DeepGreen, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                Text(email, fontSize = 12.sp)
                                Text("City: " + (app.getString("city") ?: "—"))
                                Text("Phone: " + (app.getString("contactPhone") ?: "—"))
                                Text(app.getString("description") ?: "", fontSize = 12.sp)
                                Text("Status: " + status, color = FreshGreen, fontWeight = FontWeight.SemiBold)
                                Row {
                                    TextButton(onClick = { app.reference.update("status", "Approved").addOnSuccessListener { feedback = "Seller approved." }.addOnFailureListener { feedback = "Approval failed: " + it.localizedMessage } }) { Text("Approve") }
                                    TextButton(onClick = { app.reference.update("status", "Rejected").addOnSuccessListener { feedback = "Seller rejected." }.addOnFailureListener { feedback = "Rejection failed: " + it.localizedMessage } }) { Text("Reject") }
                                }
                            }
                        }
                    }
                    if (feedback.isNotBlank()) item { Text(feedback, color = FreshGreen, fontSize = 12.sp) }
                }
                "Products" -> {
                    item {
                        Text("Add New Product", color = DeepGreen, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Price (Rs.)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), singleLine = true)
                                OutlinedTextField(value = stock, onValueChange = { stock = it.filter(Char::isDigit).take(8) }, label = { Text("Stock quantity") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), singleLine = true)
                                Box {
                                    OutlinedButton(onClick = { expanded = true }) { Text(category) }
                                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                        categories.forEach { c -> DropdownMenuItem(text = { Text(c) }, onClick = { category = c; expanded = false }) }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = isDarazProduct, onCheckedChange = { isDarazProduct = it })
                                    Column(Modifier.weight(1f)) {
                                        Text("Daraz product", fontWeight = FontWeight.SemiBold, color = DeepGreen)
                                        Text("2% commission automatically add hogi (manual product details)", fontSize = 11.sp, color = Color.Gray)
                                    }
                                }
                                val enteredPrice = price.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
                                Text("Original: Rs. " + "%.2f".format(enteredPrice), color = NixeroMuted, fontSize = 12.sp)
                                Text("Behtar: Rs. " + "%.2f".format(enteredPrice * (if (isDarazProduct) 1.02 else 1.0)), color = DeepGreen, fontWeight = FontWeight.Bold)
                                Button(onClick = {
                                    val amount = price.toDoubleOrNull()
                                    val qty = stock.toIntOrNull()
                                    when {
                                        name.trim().length !in 2..100 -> feedback = "Product name 2 se 100 characters ka hona chahiye."
                                        amount == null || !amount.isFinite() || amount <= 0 -> feedback = "Please enter a valid price greater than zero."
                                        qty == null || qty !in 0..10000000 -> feedback = "Please enter a valid stock quantity."
                                        else -> { feedback = ""; onAdd(name.trim(), amount, category, qty, isDarazProduct); name = ""; price = ""; stock = "10"; isDarazProduct = false }
                                    }
                                }, modifier = Modifier.fillMaxWidth()) { Text("Add Product") }
                                if (feedback.isNotBlank()) Text(feedback, color = if (feedback.contains("failed", true)) Color.Red else FreshGreen, fontSize = 12.sp)
                            }
                        }
                        OutlinedButton(
                            onClick = { csvLauncher.launch("text/*") },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Import Products from CSV") }
                        Text("CSV format: name, price, category, stock", color = Color.Gray, fontSize = 11.sp)
                        Text("Daraz API ke baghair CSV se products bulk add karein. Header row optional hai.", color = Color.Gray, fontSize = 11.sp)
                        Text("Your Products (" + products.size + ")", color = DeepGreen, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    if (products.isEmpty()) item { Text("No products have been added yet.", color = Color.Gray) }
                    items(products) { product ->
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(product.name, color = DeepGreen, fontWeight = FontWeight.Bold)
                                    Text("Rs. " + product.price + " • " + product.category, fontSize = 12.sp)
                                    Text("Stock: " + product.stock, color = if (product.stock > 0) FreshGreen else Color.Red, fontSize = 12.sp)
                                    OutlinedTextField(value = stockDrafts[product.id] ?: product.stock.toString(), onValueChange = { v -> stockDrafts = stockDrafts + (product.id to v.filter(Char::isDigit).take(8)) }, label = { Text("Update stock") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), singleLine = true)
                                    TextButton(onClick = {
                                        val qty = (stockDrafts[product.id] ?: product.stock.toString()).toIntOrNull()
                                        if (qty == null || qty !in 0..10000000) feedback = "Please enter a valid stock quantity."
                                        else { onUpdateStock(product, qty); stockDrafts = stockDrafts - product.id }
                                    }) { Text("Save stock") }
                                }
                                IconButton(onClick = { onDelete(product) }) { Icon(Icons.Default.Delete, "Delete", tint = Color.Red) }
                            }
                        }
                    }
                }
                "Support" -> {
                    item { Text("Customer Support (" + messages.size + ")", color = DeepGreen, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                    if (messages.isEmpty()) item { Text("There are no support messages yet.", color = Color.Gray) }
                    items(messages) { msg ->
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.padding(12.dp)) {
                                Text(msg.userEmail + " • " + msg.sender, color = DeepGreen, fontWeight = FontWeight.Bold)
                                Text(msg.text)
                                if (msg.sender == "customer") {
                                    OutlinedTextField(value = replyDrafts[msg.id] ?: "", onValueChange = { v -> replyDrafts = replyDrafts + (msg.id to v) }, modifier = Modifier.fillMaxWidth(), label = { Text("Reply to customer") })
                                    Button(enabled = !replyDrafts[msg.id].isNullOrBlank(), onClick = {
                                        onReplyMessage(msg.userId, msg.userEmail, replyDrafts[msg.id]!!.trim())
                                        replyDrafts = replyDrafts - msg.id
                                        feedback = "Reply send request submitted."
                                    }) { Text("Send Reply") }
                                }
                            }
                        }
                    }
                    if (feedback.isNotBlank()) item { Text(feedback, color = FreshGreen, fontSize = 12.sp) }
                }
            }
        }
        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) { Text("Logout") }
    }
}


@Composable
fun CustomerSettingsScreen(onLogout: () -> Unit) {
    val user = FirebaseAuth.getInstance().currentUser
    val db = remember { FirebaseFirestore.getInstance() }
    var notificationsEnabled by remember { mutableStateOf(true) }
    var language by remember { mutableStateOf("English") }
    var loading by remember { mutableStateOf(user != null) }
    var saving by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf("") }

    LaunchedEffect(user?.uid) {
        val uid = user?.uid ?: run { loading = false; return@LaunchedEffect }
        db.collection("customerSettings").document(uid).get()
            .addOnSuccessListener { doc ->
                notificationsEnabled = doc.getBoolean("notifications") ?: true
                language = doc.getString("language") ?: "English"
                loading = false
            }
            .addOnFailureListener {
                loading = false
                feedback = "Settings load nahi ho sakin. Dobara try karein."
            }
    }

    Column(
        Modifier.fillMaxSize().background(NixeroIvory).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Account Settings", color = NixeroLime, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (loading) {
            CircularProgressIndicator(color = FreshGreen)
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Order notifications", fontWeight = FontWeight.SemiBold, color = DeepGreen)
                            Text("Order status updates ke notifications", fontSize = 12.sp, color = NixeroMuted)
                        }
                        Switch(checked = notificationsEnabled, onCheckedChange = { notificationsEnabled = it })
                    }
                    Text("Language", fontWeight = FontWeight.SemiBold, color = DeepGreen)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("English", "Urdu").forEach { option ->
                            FilterChip(selected = language == option, onClick = { language = option }, label = { Text(option) })
                        }
                    }
                    Button(
                        enabled = !saving && user != null,
                        onClick = {
                            val uid = user?.uid ?: return@Button
                            saving = true
                            feedback = ""
                            db.collection("customerSettings").document(uid)
                                .set(mapOf("notifications" to notificationsEnabled, "language" to language), com.google.firebase.firestore.SetOptions.merge())
                                .addOnSuccessListener { saving = false; feedback = "Settings save ho gayi hain." }
                                .addOnFailureListener { saving = false; feedback = "Settings save nahi ho sakin. Dobara try karein." }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (saving) "Saving..." else "Save Settings") }
                }
            }
        }
        if (feedback.isNotBlank()) Text(feedback, color = FreshGreen, fontSize = 13.sp)
        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text("Logout") }
    }
}

@Composable
fun CustomerPaymentInfoScreen() {
    Column(
        Modifier.fillMaxSize().background(NixeroIvory).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Payment Methods", color = NixeroLime, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocalShipping, contentDescription = null, tint = DeepGreen)
                    Spacer(Modifier.width(8.dp))
                    Text("Cash on Delivery", color = DeepGreen, fontWeight = FontWeight.Bold)
                }
                Text("Available payment method", color = FreshGreen, fontSize = 13.sp)
                Text("Payment delivery ke waqt ki jati hai. Order confirm karne se pehle total aur delivery address check karein.", color = NixeroMuted, fontSize = 13.sp)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Online payments", color = DeepGreen, fontWeight = FontWeight.Bold)
                Text("Card, bank transfer aur wallet payments abhi app mein enabled nahi hain. Payment details enter karne ki zaroorat nahi.", color = NixeroMuted, fontSize = 13.sp)
            }
        }
    }
}
