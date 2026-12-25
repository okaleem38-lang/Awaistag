
package com.awaistag.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

private const val OWNER_EMAIL = "okaleem38@gmail.com"

private val DeepGreen = Color(0xFF126B3A)
private val FreshGreen = Color(0xFF269B58)
private val LightGreen = Color(0xFFEAF5ED)

data class ShopCategory(val name: String, val icon: ImageVector)

data class ShopProduct(
    val id: String,
    val name: String,
    val price: Double,
    val category: String
)

data class AdminOrder(
    val id: String,
    val customerName: String,
    val phone: String,
    val address: String,
    val total: String,
    val status: String,
    val paymentMethod: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NexoraApp() }
    }
}

@Composable
fun NexoraApp() {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }

    var page by remember { mutableStateOf("welcome") }
    var selectedCategory by remember { mutableStateOf("") }
    var products by remember { mutableStateOf(listOf<ShopProduct>()) }
    var cart by remember { mutableStateOf(listOf<ShopProduct>()) }
    var isOwner by remember { mutableStateOf(false) }
    var adminOrders by remember { mutableStateOf(listOf<AdminOrder>()) }

    DisposableEffect(isOwner) {
        if (isOwner) {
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
            onDispose { registration.remove() }
        } else {
            adminOrders = emptyList()
            onDispose { }
        }
    }

    // Firebase se products automatically load karein
    DisposableEffect(Unit) {
        val registration = db.collection("products")
            .addSnapshotListener { snapshot, error ->
                if (error == null && snapshot != null) {
                    products = snapshot.documents.mapNotNull { document ->
                        val name = document.getString("name") ?: return@mapNotNull null
                        val category = document.getString("category") ?: ""
                        val priceValue = document.get("price")
                        val price = when (priceValue) {
                            is Number -> priceValue.toDouble()
                            is String -> priceValue.toDoubleOrNull() ?: 0.0
                            else -> 0.0
                        }

                        ShopProduct(
                            id = document.id,
                            name = name,
                            price = price,
                            category = category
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
            "welcome" -> WelcomeScreen(
                onSignup = { page = "signup" },
                onLogin = { page = "login" },
                onGuest = {
                    isOwner = false
                    page = "home"
                },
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
                    val email = auth.currentUser?.email.orEmpty()
                    if (email.equals(OWNER_EMAIL, true)) {
                        isOwner = true
                        page = "admin"
                    } else if (page != "adminLogin") {
                        isOwner = false
                        page = "home"
                    } else {
                        auth.signOut()
                    }
                }
            )

            "admin" -> if (isOwner) {
                OwnerDashboard(
                    products = products,
                    orders = adminOrders,
                    onUpdateOrder = { order, status ->
                        db.collection("orders").document(order.id)
                            .update("status", status)
                    },
                    onAdd = { name, price, category ->
                        val data = hashMapOf(
                            "name" to name,
                            "price" to price.toString(),
                            "category" to category
                        )
                        db.collection("products").add(data)
                    },
                    onDelete = { product ->
                        db.collection("products")
                            .document(product.id)
                            .delete()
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
                products = products,
                cart = cart,
                selectedCategory = selectedCategory,
                onCategory = {
                    selectedCategory = it
                    page = "Categories"
                },
                onTab = { page = it },
                onAddCart = { cart = cart + it },
                onRemoveCart = { product -> cart = cart.toMutableList().also { it.remove(product) } },
                onClearCart = { cart = emptyList() },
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
fun WelcomeScreen(
    onSignup: () -> Unit,
    onLogin: () -> Unit,
    onGuest: () -> Unit,
    onAdmin: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(Color.White).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.ShoppingBag,
            null,
            tint = FreshGreen,
            modifier = Modifier.size(76.dp)
        )
        Text(
            "Nexora",
            fontSize = 38.sp,
            fontWeight = FontWeight.ExtraBold,
            color = DeepGreen
        )
        Text("Your Style. Your Choice.", color = FreshGreen)
        Spacer(Modifier.height(30.dp))
        Text(
            "Welcome to Nexora",
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold,
            color = DeepGreen
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onSignup, modifier = Modifier.fillMaxWidth()) {
            Text("Sign Up")
        }
        OutlinedButton(onClick = onLogin, modifier = Modifier.fillMaxWidth()) {
            Text("Login")
        }
        TextButton(onClick = onGuest) {
            Text("Continue as Guest")
        }
        Spacer(Modifier.height(20.dp))
        TextButton(onClick = onAdmin) {
            Text("Owner Admin", color = DeepGreen)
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
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    val auth = remember { FirebaseAuth.getInstance() }

    Column(
        Modifier.fillMaxSize().background(Color.White).padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            title,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = DeepGreen
        )
        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email Address") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email
            ),
            singleLine = true
        )

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true
        )

        Spacer(Modifier.height(16.dp))

        Button(
            onClick = {
                if (email.isBlank() || password.length < 6) {
                    message = "Valid email aur 6 characters ka password enter karein."
                } else {
                    loading = true

                    val task = if (buttonText == "Sign Up") {
                        auth.createUserWithEmailAndPassword(
                            email.trim(), password
                        )
                    } else {
                        auth.signInWithEmailAndPassword(
                            email.trim(), password
                        )
                    }

                    task.addOnCompleteListener { result ->
                        loading = false

                        if (result.isSuccessful) {
                            if (buttonText == "Sign Up" &&
                                !email.trim().equals(OWNER_EMAIL, true)
                            ) {
                                onSuccess()
                            } else if (buttonText != "Sign Up") {
                                onSuccess()
                            } else {
                                message = "Owner account pehle se configured hai."
                                auth.signOut()
                            }
                        } else {
                            message = result.exception?.localizedMessage
                                ?: "Login failed"
                        }
                    }
                }
            },
            enabled = !loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (loading) "Please wait..." else buttonText)
        }

        Text(message, color = Color.Red)
        TextButton(onClick = onBack) {
            Text("Back")
        }
    }
}

@Composable
fun ShoppingHome(
    page: String,
    products: List<ShopProduct>,
    cart: List<ShopProduct>,
    selectedCategory: String,
    onCategory: (String) -> Unit,
    onTab: (String) -> Unit,
    onAddCart: (ShopProduct) -> Unit,
    onRemoveCart: (ShopProduct) -> Unit,
    onClearCart: () -> Unit,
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

    var search by remember { mutableStateOf("") }
    var checkoutName by remember { mutableStateOf("") }
    var checkoutPhone by remember { mutableStateOf("") }
    var checkoutAddress by remember { mutableStateOf("") }
    var checkoutMessage by remember { mutableStateOf("") }
    var placingOrder by remember { mutableStateOf(false) }
    var orderSummaries by remember { mutableStateOf(listOf<String>()) }
    val firebaseAuth = remember { FirebaseAuth.getInstance() }
    val firestore = remember { FirebaseFirestore.getInstance() }
    val signedInUser = firebaseAuth.currentUser

    DisposableEffect(page, signedInUser?.uid) {
        val uid = signedInUser?.uid
        if (page == "Orders" && uid != null) {
            val registration = firestore.collection("orders")
                .whereEqualTo("userId", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error == null && snapshot != null) {
                        orderSummaries = snapshot.documents.map { doc ->
                            val total = doc.get("total")?.toString() ?: "0"
                            val status = doc.getString("status") ?: "Pending"
                            val created = doc.getTimestamp("createdAt")?.toDate()?.toString() ?: "Recently"
                            "Order #${doc.id.takeLast(6)} • Rs. $total • $status • $created"
                        }
                    }
                }
            onDispose { registration.remove() }
        } else {
            onDispose { }
        }
    }

    Scaffold(
        containerColor = Color(0xFFF7FAF7),
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                listOf(
                    "Home" to Icons.Default.Home,
                    "Messages" to Icons.Default.Chat,
                    "Cart" to Icons.Default.ShoppingCart,
                    "Orders" to Icons.Default.Receipt,
                    "Account" to Icons.Default.Person
                ).forEach { (name, icon) ->
                    NavigationBarItem(
                        selected = page == name,
                        onClick = { onTab(name) },
                        icon = { Icon(icon, name) },
                        label = { Text(name) }
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(
                Modifier.fillMaxWidth()
                    .background(DeepGreen)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Nexora",
                        color = Color.White,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text("Your Style. Your Choice.", color = Color.White)
                }
                Icon(
                    Icons.Default.ShoppingBag,
                    null,
                    tint = Color.White
                )
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                placeholder = { Text("Search products...") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true
            )

            when (page) {
                "Account" -> LazyColumn(
                    Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = DeepGreen)
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.AccountCircle, null, tint = Color.White, modifier = Modifier.size(48.dp))
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("My Nexora Account", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    Text("Welcome to Nexora", color = Color.White)
                                }
                            }
                        }
                    }
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.padding(14.dp)) {
                                Text("My Orders", color = DeepGreen, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Spacer(Modifier.height(10.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    AccountShortcut("To Pay", Icons.Default.Payment) { onTab("Orders") }
                                    AccountShortcut("To Ship", Icons.Default.LocalShipping) { onTab("Orders") }
                                    AccountShortcut("To Receive", Icons.Default.Inventory) { onTab("Orders") }
                                    AccountShortcut("Returns", Icons.Default.AssignmentReturn) { onTab("Orders") }
                                }
                            }
                        }
                    }
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column {
                                AccountMenuRow("My Orders", Icons.Default.Receipt) { onTab("Orders") }
                                AccountMenuRow("Messages & Customer Support", Icons.Default.Chat) { onTab("Messages") }
                                AccountMenuRow("My Cart", Icons.Default.ShoppingCart) { onTab("Cart") }
                                AccountMenuRow("My Wishlist", Icons.Default.Favorite) { }
                                AccountMenuRow("My Vouchers & Coupons", Icons.Default.LocalOffer) { }
                                AccountMenuRow("Address Book", Icons.Default.LocationOn) { }
                                AccountMenuRow("Payment Methods", Icons.Default.CreditCard) { }
                                AccountMenuRow("Recently Viewed", Icons.Default.History) { }
                                AccountMenuRow("Help Centre & FAQs", Icons.Default.Help) { onTab("Messages") }
                                AccountMenuRow("Settings & Privacy", Icons.Default.Settings) { }
                            }
                        }
                    }
                    item {
                        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Logout, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Logout")
                        }
                        Text(
                            "Note: Wishlist, vouchers, addresses, payments and settings will need Firebase setup before they can save real data.",
                            color = Color.Gray,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                "Cart" -> LazyColumn(
                    Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text("My Cart (${cart.size})", fontSize = 22.sp, color = DeepGreen, fontWeight = FontWeight.Bold)
                    }
                    items(cart) { product ->
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(product.name, color = DeepGreen, fontWeight = FontWeight.Bold)
                                    Text("Rs. ${product.price}")
                                }
                                TextButton(onClick = { onRemoveCart(product) }) { Text("Remove") }
                            }
                        }
                    }
                    item {
                        Text("Total: Rs. ${cart.sumOf { it.price }}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Delivery details", color = DeepGreen, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = checkoutName, onValueChange = { checkoutName = it }, label = { Text("Full name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = checkoutPhone, onValueChange = { checkoutPhone = it }, label = { Text("Phone number") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                        OutlinedTextField(value = checkoutAddress, onValueChange = { checkoutAddress = it }, label = { Text("Complete delivery address") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                        Text("Payment: Cash on Delivery (COD)", color = DeepGreen, fontWeight = FontWeight.SemiBold)
                        Button(
                            onClick = {
                                val user = firebaseAuth.currentUser
                                if (user == null) {
                                    checkoutMessage = "Order place karne ke liye pehle Login karein."
                                } else if (cart.isEmpty()) {
                                    checkoutMessage = "Aapka cart khaali hai."
                                } else if (checkoutName.isBlank() || checkoutPhone.isBlank() || checkoutAddress.isBlank()) {
                                    checkoutMessage = "Name, phone aur address fill karein."
                                } else {
                                    placingOrder = true
                                    checkoutMessage = ""
                                    val itemData = cart.map { product ->
                                        hashMapOf<String, Any>(
                                            "productId" to product.id,
                                            "name" to product.name,
                                            "price" to product.price,
                                            "category" to product.category,
                                            "quantity" to 1
                                        )
                                    }
                                    val orderData = hashMapOf<String, Any>(
                                        "userId" to user.uid,
                                        "userEmail" to (user.email ?: ""),
                                        "customerName" to checkoutName.trim(),
                                        "phone" to checkoutPhone.trim(),
                                        "address" to checkoutAddress.trim(),
                                        "items" to itemData,
                                        "total" to cart.sumOf { it.price },
                                        "status" to "Pending",
                                        "paymentMethod" to "Cash on Delivery",
                                        "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                                    )
                                    firestore.collection("orders").add(orderData)
                                        .addOnSuccessListener {
                                            placingOrder = false
                                            checkoutMessage = "Order submit ho gaya. My Orders mein status dekhein."
                                            onClearCart()
                                            onTab("Orders")
                                        }
                                        .addOnFailureListener { error ->
                                            placingOrder = false
                                            checkoutMessage = error.localizedMessage ?: "Order submit nahi ho saka."
                                        }
                                }
                            },
                            enabled = !placingOrder && cart.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (placingOrder) "Submitting..." else "Place Order")
                        }
                        Text(checkoutMessage, color = if (checkoutMessage.contains("ho gaya")) DeepGreen else Color.Red)
                        Text("COD order Firebase mein save hoga. Online payment abhi available nahi.", color = Color.Gray, fontSize = 12.sp)
                    }
                }

                "Orders" -> LazyColumn(
                    Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item { Text("My Orders", fontSize = 23.sp, color = DeepGreen, fontWeight = FontWeight.Bold) }
                    if (signedInUser == null) {
                        item { Text("Apne orders dekhne ke liye Login karein.") }
                    } else if (orderSummaries.isEmpty()) {
                        item { Text("Abhi koi order nahi mila.") }
                    } else {
                        items(orderSummaries) { summary ->
                            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                                Text(summary, modifier = Modifier.padding(14.dp), color = DeepGreen)
                            }
                        }
                    }
                }

                "Messages" -> CustomerMessagesScreen()

                else -> Row(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.width(145.dp)
                            .fillMaxHeight()
                            .background(Color.White)
                    ) {
                        Text(
                            "CATEGORIES",
                            color = DeepGreen,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(10.dp)
                        )

                        LazyColumn {
                            items(categories) { category ->
                                Column(
                                    Modifier.fillMaxWidth()
                                        .clickable {
                                            onCategory(category.name)
                                        }
                                        .background(
                                            if (selectedCategory == category.name)
                                                LightGreen else Color.White
                                        )
                                        .padding(10.dp)
                                ) {
                                    Icon(
                                        category.icon,
                                        null,
                                        tint = DeepGreen
                                    )
                                    Text(
                                        category.name,
                                        color = DeepGreen,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                HorizontalDivider(color = LightGreen)
                            }
                        }
                    }

                    LazyColumn(
                        Modifier.fillMaxSize().padding(10.dp)
                    ) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = DeepGreen
                                )
                            ) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(
                                        "WELCOME TO NEXORA",
                                        color = Color.White
                                    )
                                    Text(
                                        "Discover Your Favourite Things",
                                        color = Color.White,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(Modifier.height(16.dp))

                            Text(
                                if (selectedCategory.isBlank())
                                    "Recommended For You"
                                else selectedCategory,
                                color = DeepGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        val filtered = products.filter {
                            (selectedCategory.isBlank() ||
                                it.category == selectedCategory) &&
                                it.name.contains(search, true)
                        }

                        items(filtered) { product ->
                            Card(
                                Modifier.fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color.White
                                )
                            ) {
                                Column(Modifier.padding(14.dp)) {
                                    Text(
                                        product.name,
                                        color = DeepGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text("Rs. ${product.price}")
                                    Button(
                                        onClick = { onAddCart(product) }
                                    ) {
                                        Text("Add to Cart")
                                    }
                                }
                            }
                        }

                        if (filtered.isEmpty()) {
                            item {
                                Text(
                                    "Products abhi available nahi hain.",
                                    modifier = Modifier.padding(16.dp),
                                    color = DeepGreen
                                )
                            }
                        }
                    }
                }
            }
        }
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
fun CustomerMessagesScreen() {
    var draft by remember { mutableStateOf("") }
    var sentMessages by remember { mutableStateOf(listOf<String>()) }

    Column(
        Modifier.fillMaxSize().background(Color(0xFFF7FAF7)).padding(16.dp)
    ) {
        Text(
            "Messages",
            fontSize = 25.sp,
            color = DeepGreen,
            fontWeight = FontWeight.Bold
        )
        Text("Nexora Customer Support", color = FreshGreen)
        Spacer(Modifier.height(12.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("Welcome to Nexora Support", fontWeight = FontWeight.Bold, color = DeepGreen)
                Text("Yahan aap apne order ya shopping ke sawal likh sakte hain.")
            }
        }

        Spacer(Modifier.height(12.dp))
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            items(sentMessages) { message ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = LightGreen)
                ) {
                    Text(message, modifier = Modifier.padding(12.dp), color = DeepGreen)
                }
            }
        }

        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Type a message...") },
            trailingIcon = {
                IconButton(onClick = {
                    if (draft.isNotBlank()) {
                        sentMessages = sentMessages + draft.trim()
                        draft = ""
                    }
                }) {
                    Icon(Icons.Default.Send, contentDescription = "Send message", tint = DeepGreen)
                }
            }
        )
        Text(
            "Demo chat: messages abhi device par hi rehte hain.",
            color = Color.Gray,
            fontSize = 11.sp
        )
    }
}

@Composable
fun OwnerDashboard(
    products: List<ShopProduct>,
    orders: List<AdminOrder>,
    onUpdateOrder: (AdminOrder, String) -> Unit,
    onAdd: (String, Double, String) -> Unit,
    onDelete: (ShopProduct) -> Unit,
    onLogout: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Tech & Gadgets") }
    var expanded by remember { mutableStateOf(false) }

    val categories = listOf(
        "Tech & Gadgets",
        "Fashion Studio",
        "Home & Decor",
        "Beauty & Care",
        "Daily Essentials",
        "Sports & Fitness",
        "Toys & Games",
        "Books & Stationery",
        "Auto Accessories",
        "Kids & Baby"
    )

    Column(
        Modifier.fillMaxSize()
            .background(Color(0xFFF7FAF7))
            .padding(16.dp)
    ) {
        Text(
            "Nexora Super Admin",
            fontSize = 25.sp,
            color = DeepGreen,
            fontWeight = FontWeight.Bold
        )
        Text("Owner: $OWNER_EMAIL", color = FreshGreen)
        Spacer(Modifier.height(12.dp))
        Text("Customer Orders (${orders.size})", fontWeight = FontWeight.Bold, color = DeepGreen, fontSize = 18.sp)
        if (orders.isEmpty()) {
            Text("Abhi koi customer order nahi hai.", color = Color.Gray)
        } else {
            LazyColumn(Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(orders) { order ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Order #${order.id.takeLast(6)} • Rs. ${order.total}", color = DeepGreen, fontWeight = FontWeight.Bold)
                            Text(order.customerName + " • " + order.phone)
                            Text(order.address)
                            Text("Payment: ${order.paymentMethod} • Status: ${order.status}", color = FreshGreen)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(onClick = { onUpdateOrder(order, "Processing") }) { Text("Process") }
                                TextButton(onClick = { onUpdateOrder(order, "Shipped") }) { Text("Ship") }
                                TextButton(onClick = { onUpdateOrder(order, "Delivered") }) { Text("Delivered") }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Product Name") },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = price,
            onValueChange = { price = it },
            label = { Text("Price (Rs.)") },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Box {
            OutlinedButton(onClick = { expanded = true }) {
                Text(category)
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                categories.forEach {
                    DropdownMenuItem(
                        text = { Text(it) },
                        onClick = {
                            category = it
                            expanded = false
                        }
                    )
                }
            }
        }

        Button(
            onClick = {
                val amount = price.toDoubleOrNull()
                if (name.isNotBlank() && amount != null && amount > 0) {
                    onAdd(name.trim(), amount, category)
                    name = ""
                    price = ""
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Add Product")
        }

        Spacer(Modifier.height(16.dp))

        Text(
            "Products (${products.size})",
            fontWeight = FontWeight.Bold,
            color = DeepGreen
        )

        LazyColumn(Modifier.weight(1f)) {
            items(products) { product ->
                Card(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                product.name,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Rs. ${product.price} • ${product.category}"
                            )
                        }

                        IconButton(
                            onClick = { onDelete(product) }
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                "Delete",
                                tint = Color.Red
                            )
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Logout")
        }
    }
}
