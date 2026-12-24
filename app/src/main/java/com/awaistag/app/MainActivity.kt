
package com.awaistag.app

import android.os.Bundle
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class Product(
    val id: Int,
    val name: String,
    val price: Int,
    val category: String,
    val seller: String,
    val stock: Int = 10,
    val imageUri: String? = null
)

data class ProductReview(
    val productId: Int,
    val customer: String,
    val rating: Int,
    val comment: String
)

data class OrderItem(
    val productId: Int,
    val productName: String,
    val seller: String,
    val quantity: Int,
    val price: Int,
    val status: String = "Pending"
)

data class DemoOrder(
    val id: Int,
    val customer: String,
    val address: String,
    val items: List<OrderItem>,
    val total: Int
)

data class AppNotification(
    val id: Int,
    val message: String,
    val time: String
)

data class SavedData(
    val products: List<Product>,
    val reviews: List<ProductReview>,
    val orders: List<DemoOrder>,
    val cartIds: List<Int>,
    val wishlistIds: List<Int>,
    val notifications: List<AppNotification>,
    val name: String,
    val email: String,
    val address: String,
    val role: String
)

fun loadSavedData(context: Context): SavedData {
    val prefs = context.getSharedPreferences(
        "awaistag_data",
        Context.MODE_PRIVATE
    )

    val defaultProducts = listOf(
        Product(1, "Smart Watch", 2500, "Electronics", "Awaistag Store", 15),
        Product(2, "Shoes", 3500, "Fashion", "Awaistag Store", 20),
        Product(3, "Headphones", 1800, "Electronics", "Awaistag Store", 12)
    )

    return try {
        val productArray = JSONArray(
            prefs.getString("products", "[]")
        )
        val products = mutableListOf<Product>()

        if (productArray.length() == 0) {
            products.addAll(defaultProducts)
        } else {
            for (i in 0 until productArray.length()) {
                val o = productArray.getJSONObject(i)
                products.add(
                    Product(
                        o.getInt("id"),
                        o.getString("name"),
                        o.getInt("price"),
                        o.getString("category"),
                        o.getString("seller"),
                        o.optInt("stock", 10),
                        o.optString("image", "").ifBlank { null }
                    )
                )
            }
        }

        val reviewArray = JSONArray(
            prefs.getString("reviews", "[]")
        )
        val reviews = mutableListOf<ProductReview>()

        for (i in 0 until reviewArray.length()) {
            val o = reviewArray.getJSONObject(i)
            reviews.add(
                ProductReview(
                    o.getInt("productId"),
                    o.getString("customer"),
                    o.getInt("rating"),
                    o.getString("comment")
                )
            )
        }

        val orderArray = JSONArray(
            prefs.getString("orders", "[]")
        )
        val orders = mutableListOf<DemoOrder>()

        for (i in 0 until orderArray.length()) {
            val o = orderArray.getJSONObject(i)
            val itemArray = o.getJSONArray("items")
            val items = mutableListOf<OrderItem>()

            for (j in 0 until itemArray.length()) {
                val item = itemArray.getJSONObject(j)
                items.add(
                    OrderItem(
                        item.getInt("productId"),
                        item.getString("productName"),
                        item.getString("seller"),
                        item.getInt("quantity"),
                        item.getInt("price"),
                        item.optString("status", "Pending")
                    )
                )
            }

            orders.add(
                DemoOrder(
                    o.getInt("id"),
                    o.getString("customer"),
                    o.getString("address"),
                    items,
                    o.getInt("total")
                )
            )
        }

        fun readIds(key: String): List<Int> {
            val array = JSONArray(prefs.getString(key, "[]"))
            return (0 until array.length()).map {
                array.getInt(it)
            }
        }

        val notificationArray = JSONArray(
            prefs.getString("notifications", "[]")
        )
        val notifications = mutableListOf<AppNotification>()

        for (i in 0 until notificationArray.length()) {
            val o = notificationArray.getJSONObject(i)
            notifications.add(
                AppNotification(
                    o.getInt("id"),
                    o.getString("message"),
                    o.getString("time")
                )
            )
        }

        SavedData(
            products,
            reviews,
            orders,
            readIds("cart"),
            readIds("wishlist"),
            notifications,
            prefs.getString("name", "Customer") ?: "Customer",
            prefs.getString("email", "") ?: "",
            prefs.getString("address", "") ?: "",
            prefs.getString("role", "Customer") ?: "Customer"
        )
    } catch (e: Exception) {
        SavedData(
            defaultProducts,
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
            "Customer",
            "",
            "",
            "Customer"
        )
    }
}

fun saveData(
    context: Context,
    products: List<Product>,
    reviews: List<ProductReview>,
    orders: List<DemoOrder>,
    cart: List<Product>,
    wishlist: List<Int>,
    notifications: List<AppNotification>,
    name: String,
    email: String,
    address: String,
    role: String
) {
    val productArray = JSONArray()
    products.forEach {
        productArray.put(
            JSONObject().apply {
                put("id", it.id)
                put("name", it.name)
                put("price", it.price)
                put("category", it.category)
                put("seller", it.seller)
                put("stock", it.stock)
                put("image", it.imageUri ?: "")
            }
        )
    }

    val reviewArray = JSONArray()
    reviews.forEach {
        reviewArray.put(
            JSONObject().apply {
                put("productId", it.productId)
                put("customer", it.customer)
                put("rating", it.rating)
                put("comment", it.comment)
            }
        )
    }

    val orderArray = JSONArray()
    orders.forEach { order ->
        val itemArray = JSONArray()
        order.items.forEach {
            itemArray.put(
                JSONObject().apply {
                    put("productId", it.productId)
                    put("productName", it.productName)
                    put("seller", it.seller)
                    put("quantity", it.quantity)
                    put("price", it.price)
                    put("status", it.status)
                }
            )
        }

        orderArray.put(
            JSONObject().apply {
                put("id", order.id)
                put("customer", order.customer)
                put("address", order.address)
                put("total", order.total)
                put("items", itemArray)
            }
        )
    }

    fun idsToJson(ids: List<Int>): JSONArray {
        val array = JSONArray()
        ids.forEach { array.put(it) }
        return array
    }

    val notificationArray = JSONArray()
    notifications.forEach {
        notificationArray.put(
            JSONObject().apply {
                put("id", it.id)
                put("message", it.message)
                put("time", it.time)
            }
        )
    }

    context.getSharedPreferences(
        "awaistag_data",
        Context.MODE_PRIVATE
    ).edit().apply {
        putString("products", productArray.toString())
        putString("reviews", reviewArray.toString())
        putString("orders", orderArray.toString())
        putString("cart", idsToJson(cart.map { it.id }).toString())
        putString("wishlist", idsToJson(wishlist).toString())
        putString("notifications", notificationArray.toString())
        putString("name", name)
        putString("email", email)
        putString("address", address)
        putString("role", role)
        apply()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                AwaistagApp()
            }
        }
    }
}

@Composable
fun ProductPhoto(imageUri: String?) {
    val context = LocalContext.current
    var bitmap by remember(imageUri) {
        mutableStateOf<android.graphics.Bitmap?>(null)
    }

    LaunchedEffect(imageUri) {
        bitmap = if (imageUri.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(
                        Uri.parse(imageUri)
                    )?.use {
                        BitmapFactory.decodeStream(it)
                    }
                } catch (e: Exception) {
                    null
                }
            }
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = "Product Image",
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp),
            contentScale = ContentScale.Crop
        )
    } else {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(75.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("Product Image")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AwaistagApp() {
    val context = LocalContext.current
    val saved = remember { loadSavedData(context) }

    val products = remember {
        mutableStateListOf<Product>().apply {
            addAll(saved.products)
        }
    }
    val reviews = remember {
        mutableStateListOf<ProductReview>().apply {
            addAll(saved.reviews)
        }
    }
    val orders = remember {
        mutableStateListOf<DemoOrder>().apply {
            addAll(saved.orders)
        }
    }
    val wishlist = remember {
        mutableStateListOf<Int>().apply {
            addAll(saved.wishlistIds)
        }
    }
    val notifications = remember {
        mutableStateListOf<AppNotification>().apply {
            addAll(saved.notifications)
        }
    }
    val cart = remember {
        mutableStateListOf<Product>().apply {
            saved.cartIds.forEach { id ->
                saved.products.find { it.id == id }?.let { add(it) }
            }
        }
    }

    var userName by remember { mutableStateOf(saved.name) }
    var email by remember { mutableStateOf(saved.email) }
    var address by remember { mutableStateOf(saved.address) }
    var role by remember { mutableStateOf(saved.role) }
    var loggedIn by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf("Home") }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    var newProductName by remember { mutableStateOf("") }
    var newProductPrice by remember { mutableStateOf("") }
    var newProductCategory by remember { mutableStateOf("") }
    var newProductStock by remember { mutableStateOf("10") }
    var selectedImageUri by remember { mutableStateOf<String?>(null) }

    var reviewProductId by remember { mutableIntStateOf(-1) }
    var reviewRating by remember { mutableIntStateOf(5) }
    var reviewComment by remember { mutableStateOf("") }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            selectedImageUri = uri.toString()
        }
    }

    fun saveAll() {
        saveData(
            context,
            products.toList(),
            reviews.toList(),
            orders.toList(),
            cart.toList(),
            wishlist.toList(),
            notifications.toList(),
            userName,
            email,
            address,
            role
        )
    }

    fun notifyUser(message: String) {
        notifications.add(
            0,
            AppNotification(
                (notifications.maxOfOrNull { it.id } ?: 0) + 1,
                message,
                "Just now"
            )
        )
        saveAll()
    }

    LaunchedEffect(
        products.toList(),
        reviews.toList(),
        orders.toList(),
        cart.map { it.id },
        wishlist.toList(),
        notifications.toList(),
        userName,
        email,
        address,
        role
    ) {
        saveAll()
    }

    val categories = listOf("All") + products.map {
        it.category
    }.distinct()

    val filteredProducts = products.filter {
        it.name.contains(searchQuery, true) &&
            (selectedCategory == "All" ||
                it.category == selectedCategory)
    }

    val myOrders = orders.filter { it.customer == userName }
    val myProducts = products.filter { it.seller == userName }
    val mySellerOrders = orders.filter { order ->
        order.items.any { it.seller == userName }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "AWAISTAG",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                actions = {
                    if (loggedIn) {
                        TextButton(
                            onClick = { page = "Notifications" }
                        ) {
                            Text("Alerts ${notifications.size}")
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (loggedIn) {
                NavigationBar {
                    NavigationBarItem(
                        selected = page == "Home",
                        onClick = { page = "Home" },
                        icon = { Text("⌂") },
                        label = { Text("Home") }
                    )
                    NavigationBarItem(
                        selected = page == "Wishlist",
                        onClick = { page = "Wishlist" },
                        icon = { Text("♥") },
                        label = { Text("Wishlist") }
                    )
                    NavigationBarItem(
                        selected = page == "Cart",
                        onClick = { page = "Cart" },
                        icon = { Text("🛒") },
                        label = { Text("Cart") }
                    )
                    NavigationBarItem(
                        selected = page == "Dashboard",
                        onClick = { page = "Dashboard" },
                        icon = { Text("▦") },
                        label = { Text("Dashboard") }
                    )
                }
            }
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            if (!loggedIn) {
                Text(
                    "Welcome to Awaistag",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text("Your Shopping Marketplace")

                OutlinedTextField(
                    value = userName,
                    onValueChange = { userName = it },
                    label = { Text("Your Name") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Account Type")
                listOf("Customer", "Seller", "Admin").forEach {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = role == it,
                            onClick = { role = it }
                        )
                        Text(it)
                    }
                }

                Button(
                    onClick = {
                        if (userName.isNotBlank()) {
                            loggedIn = true
                            page = "Dashboard"
                            notifyUser("Welcome to Awaistag, $userName!")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Continue")
                }

                Text("Demo login only. Online account security is not connected.")

            } else {

                when (page) {

                    "Dashboard" -> {
                        Text(
                            "$role Dashboard",
                            style = MaterialTheme.typography.headlineMedium
                        )

                        if (role == "Customer") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Column(Modifier.padding(18.dp)) {
                                    Text("Shopping Overview")
                                    Text("My Orders: ${myOrders.size}")
                                    Text("Wishlist: ${wishlist.size}")
                                    Text("Cart Items: ${cart.size}")
                                    Text(
                                        "Total Spent: Rs. ${
                                            myOrders.sumOf { it.total }
                                        }"
                                    )
                                }
                            }
                            Button(
                                onClick = { page = "Orders" },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("My Orders")
                            }
                            Button(
                                onClick = { page = "Wishlist" },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("My Wishlist")
                            }
                        }

                        if (role == "Seller") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(18.dp)) {
                                    Text("Seller Overview")
                                    Text("My Products: ${myProducts.size}")
                                    Text("Available Stock: ${myProducts.sumOf { it.stock }}")
                                    Text("My Orders: ${mySellerOrders.size}")
                                    Text(
                                        "Pending Orders: ${
                                            mySellerOrders.sumOf { order ->
                                                order.items.count {
                                                    it.seller == userName &&
                                                        it.status == "Pending"
                                                }
                                            }
                                        }"
                                    )
                                }
                            }
                            Button(
                                onClick = { page = "Seller" },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Manage Products")
                            }
                            Button(
                                onClick = { page = "SellerOrders" },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Manage Orders")
                            }
                        }

                        if (role == "Admin") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(18.dp)) {
                                    Text("Admin Overview")
                                    Text("Products: ${products.size}")
                                    Text("Orders: ${orders.size}")
                                    Text("Reviews: ${reviews.size}")
                                    Text("Total Stock: ${products.sumOf { it.stock }}")
                                }
                            }
                            Button(
                                onClick = { page = "Admin" },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Open Admin Panel")
                            }
                        }

                        Button(
                            onClick = { page = "Profile" },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("My Profile")
                        }
                    }

                    "Home" -> {
                        Text(
                            "Discover Products",
                            style = MaterialTheme.typography.headlineMedium
                        )

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Search products") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Categories")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            categories.forEach { category ->
                                FilterChip(
                                    selected = selectedCategory == category,
                                    onClick = { selectedCategory = category },
                                    label = { Text(category) }
                                )
                            }
                        }

                        Text("Products: ${filteredProducts.size}")

                        filteredProducts.forEach { product ->
                            val productReviews = reviews.filter {
                                it.productId == product.id
                            }
                            val isFavourite = wishlist.contains(product.id)
                            val cartQuantity = cart.count {
                                it.id == product.id
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Column(
                                    Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    ProductPhoto(product.imageUri)
                                    Text(
                                        product.name,
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Text("Category: ${product.category}")
                                    Text("Seller: ${product.seller}")
                                    Text(
                                        "Rs. ${product.price}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text("Stock: ${product.stock}")

                                    Text(
                                        if (productReviews.isEmpty()) {
                                            "No reviews yet"
                                        } else {
                                            "Rating: %.1f / 5".format(
                                                productReviews.map {
                                                    it.rating
                                                }.average()
                                            )
                                        }
                                    )

                                    OutlinedButton(
                                        onClick = {
                                            if (isFavourite) {
                                                wishlist.remove(product.id)
                                                notifyUser(
                                                    "${product.name} removed from wishlist."
                                                )
                                            } else {
                                                wishlist.add(product.id)
                                                notifyUser(
                                                    "${product.name} added to wishlist."
                                                )
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            if (isFavourite) {
                                                "♥ Saved to Wishlist"
                                            } else {
                                                "♡ Add to Wishlist"
                                            }
                                        )
                                    }

                                    Button(
                                        enabled = product.stock > cartQuantity,
                                        onClick = {
                                            if (product.stock > cartQuantity) {
                                                cart.add(product)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Add to Cart")
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            reviewProductId = product.id
                                            reviewRating = 5
                                            reviewComment = ""
                                            page = "Review"
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Write Review")
                                    }

                                    productReviews.forEach {
                                        HorizontalDivider()
                                        Text(
                                            "${it.customer}: ${"⭐".repeat(it.rating)}"
                                        )
                                        Text(it.comment)
                                    }
                                }
                            }
                        }
                    }

                    "Wishlist" -> {
                        Text(
                            "My Wishlist",
                            style = MaterialTheme.typography.headlineMedium
                        )

                        val savedProducts = products.filter {
                            wishlist.contains(it.id)
                        }

                        if (savedProducts.isEmpty()) {
                            Text("Your wishlist is empty.")
                        }

                        savedProducts.forEach { product ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    ProductPhoto(product.imageUri)
                                    Text(product.name)
                                    Text("Rs. ${product.price}")
                                    Text("Stock: ${product.stock}")

                                    Button(
                                        onClick = {
                                            if (product.stock > cart.count {
                                                    it.id == product.id
                                                }
                                            ) {
                                                cart.add(product)
                                            }
                                        },
                                        enabled = product.stock > 0,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Add to Cart")
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            wishlist.remove(product.id)
                                            notifyUser(
                                                "${product.name} removed from wishlist."
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Remove from Wishlist")
                                    }
                                }
                            }
                        }
                    }

                    "Cart" -> {
                        Text(
                            "My Cart",
                            style = MaterialTheme.typography.headlineMedium
                        )

                        if (cart.isEmpty()) {
                            Text("Your cart is empty.")
                        }

                        cart.toList().forEach { item ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(item.name)
                                    Text("Rs. ${item.price}")
                                    OutlinedButton(
                                        onClick = {
                                            cart.remove(item)
                                        }
                                    ) {
                                        Text("Remove")
                                    }
                                }
                            }
                        }

                        val total = cart.sumOf { it.price }
                        Text(
                            "Total: Rs. $total",
                            style = MaterialTheme.typography.titleLarge
                        )

                        Button(
                            onClick = {
                                if (cart.isNotEmpty()) {
                                    val quantities = cart.groupingBy {
                                        it.id
                                    }.eachCount()

                                    val available = quantities.all {
                                            (id, quantity) ->
                                        products.find { it.id == id }
                                            ?.stock?.let { it >= quantity } == true
                                    }

                                    if (available) {
                                        val items = quantities.mapNotNull {
                                                (id, quantity) ->
                                            products.find { it.id == id }?.let {
                                                OrderItem(
                                                    it.id,
                                                    it.name,
                                                    it.seller,
                                                    quantity,
                                                    it.price
                                                )
                                            }
                                        }

                                        quantities.forEach { (id, quantity) ->
                                            val index = products.indexOfFirst {
                                                it.id == id
                                            }
                                            if (index >= 0) {
                                                products[index] =
                                                    products[index].copy(
                                                        stock = products[index].stock - quantity
                                                    )
                                            }
                                        }

                                        val orderId =
                                            (orders.maxOfOrNull { it.id } ?: 0) + 1

                                        orders.add(
                                            DemoOrder(
                                                orderId,
                                                userName,
                                                address,
                                                items,
                                                total
                                            )
                                        )

                                        cart.clear()
                                        notifyUser("Order #$orderId placed successfully.")
                                        page = "Orders"
                                    } else {
                                        notifyUser(
                                            "Order could not be placed. Stock unavailable."
                                        )
                                    }
                                }
                            },
                            enabled = cart.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Place Order")
                        }
                    }

                    "Review" -> {
                        Text(
                            "Write Product Review",
                            style = MaterialTheme.typography.headlineMedium
                        )

                        val product = products.find {
                            it.id == reviewProductId
                        }
                        Text("Product: ${product?.name ?: ""}")

                        Text("Your Rating")
                        Row {
                            (1..5).forEach { star ->
                                TextButton(
                                    onClick = { reviewRating = star }
                                ) {
                                    Text(
                                        if (star <= reviewRating) "⭐" else "☆"
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = reviewComment,
                            onValueChange = { reviewComment = it },
                            label = { Text("Your Review") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                if (product != null &&
                                    reviewComment.isNotBlank()
                                ) {
                                    reviews.add(
                                        ProductReview(
                                            reviewProductId,
                                            userName,
                                            reviewRating,
                                            reviewComment.trim()
                                        )
                                    )
                                    notifyUser("Your review was saved.")
                                    page = "Home"
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Submit Review")
                        }
                    }

                    "Orders" -> {
                        Text(
                            "My Orders",
                            style = MaterialTheme.typography.headlineMedium
                        )

                        if (myOrders.isEmpty()) {
                            Text("No orders yet.")
                        }

                        myOrders.forEach { order ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("Order #${order.id}")
                                    Text("Total: Rs. ${order.total}")
                                    Text("Address: ${order.address}")
                                    order.items.forEach {
                                        HorizontalDivider()
                                        Text("${it.productName} x ${it.quantity}")
                                        Text("Seller: ${it.seller}")
                                        Text("Status: ${it.status}")
                                    }
                                }
                            }
                        }
                    }

                    "Notifications" -> {
                        Text(
                            "Notifications",
                            style = MaterialTheme.typography.headlineMedium
                        )

                        Button(
                            onClick = {
                                notifications.clear()
                                saveAll()
                            },
                            enabled = notifications.isNotEmpty()
                        ) {
                            Text("Clear All")
                        }

                        if (notifications.isEmpty()) {
                            Text("No notifications.")
                        }

                        notifications.forEach {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(it.message)
                                    Text(
                                        it.time,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    "Profile" -> {
                        Text(
                            "My Profile",
                            style = MaterialTheme.typography.headlineMedium
                        )

                        OutlinedTextField(
                            value = userName,
                            onValueChange = { userName = it },
                            label = { Text("Name") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Email") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Delivery Address") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                saveAll()
                                notifyUser("Profile saved.")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Profile")
                        }

                        OutlinedButton(
                            onClick = {
                                saveAll()
                                loggedIn = false
                                page = "Home"
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Logout")
                        }
                    }

                    "Seller" -> {
                        Text(
                            "Seller Panel",
                            style = MaterialTheme.typography.headlineMedium
                        )

                        OutlinedTextField(
                            value = newProductName,
                            onValueChange = { newProductName = it },
                            label = { Text("Product Name") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newProductPrice,
                            onValueChange = { newProductPrice = it },
                            label = { Text("Price") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newProductCategory,
                            onValueChange = { newProductCategory = it },
                            label = { Text("Category") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newProductStock,
                            onValueChange = { newProductStock = it },
                            label = { Text("Stock") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = { imagePicker.launch(arrayOf("image/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Choose Product Image")
                        }

                        if (selectedImageUri != null) {
                            ProductPhoto(selectedImageUri)
                        }

                        Button(
                            onClick = {
                                val price = newProductPrice.toIntOrNull()
                                val stock = newProductStock.toIntOrNull()

                                if (newProductName.isNotBlank() &&
                                    newProductCategory.isNotBlank() &&
                                    price != null && price > 0 &&
                                    stock != null && stock >= 0
                                ) {
                                    val id =
                                        (products.maxOfOrNull { it.id } ?: 0) + 1

                                    products.add(
                                        Product(
                                            id,
                                            newProductName.trim(),
                                            price,
                                            newProductCategory.trim(),
                                            userName,
                                            stock,
                                            selectedImageUri
                                        )
                                    )

                                    notifyUser(
                                        "Product ${newProductName.trim()} added."
                                    )

                                    newProductName = ""
                                    newProductPrice = ""
                                    newProductCategory = ""
                                    newProductStock = "10"
                                    selectedImageUri = null
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Add Product")
                        }

                        Text("My Products")

                        myProducts.forEach { product ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    ProductPhoto(product.imageUri)
                                    Text(product.name)
                                    Text("Price: Rs. ${product.price}")
                                    Text("Stock: ${product.stock}")

                                    Row {
                                        Button(
                                            onClick = {
                                                val i = products.indexOfFirst {
                                                    it.id == product.id
                                                }
                                                if (i >= 0) {
                                                    products[i] =
                                                        products[i].copy(
                                                            stock = products[i].stock + 1
                                                        )
                                                }
                                            }
                                        ) {
                                            Text("+ Stock")
                                        }

                                        Spacer(Modifier.width(8.dp))

                                        Button(
                                            onClick = {
                                                val i = products.indexOfFirst {
                                                    it.id == product.id
                                                }
                                                if (i >= 0 &&
                                                    products[i].stock > 0
                                                ) {
                                                    products[i] =
                                                        products[i].copy(
                                                            stock = products[i].stock - 1
                                                        )
                                                }
                                            }
                                        ) {
                                            Text("- Stock")
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            products.removeAll {
                                                it.id == product.id
                                            }
                                            wishlist.remove(product.id)
                                            cart.removeAll {
                                                it.id == product.id
                                            }
                                            notifyUser(
                                                "Product ${product.name} removed."
                                            )
                                        }
                                    ) {
                                        Text("Delete Product")
                                    }
                                }
                            }
                        }
                    }

                    "SellerOrders" -> {
                        Text(
                            "Seller Orders",
                            style = MaterialTheme.typography.headlineMedium
                        )

                        if (mySellerOrders.isEmpty()) {
                            Text("No seller orders yet.")
                        }

                        mySellerOrders.forEach { order ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("Order #${order.id}")
                                    Text("Customer: ${order.customer}")
                                    Text("Address: ${order.address}")

                                    order.items.filter {
                                        it.seller == userName
                                    }.forEach { item ->
                                        HorizontalDivider()
                                        Text(item.productName)
                                        Text("Quantity: ${item.quantity}")
                                        Text("Status: ${item.status}")

                                        Row(
                                            horizontalArrangement =
                                                Arrangement.spacedBy(4.dp)
                                        ) {
                                            listOf(
                                                "Confirmed",
                                                "Shipped",
                                                "Delivered"
                                            ).forEach { status ->
                                                TextButton(
                                                    onClick = {
                                                        val index =
                                                            orders.indexOfFirst {
                                                                it.id == order.id
                                                            }

                                                        if (index >= 0) {
                                                            val updated =
                                                                order.items.map {
                                                                    if (it.productId ==
                                                                        item.productId &&
                                                                        it.seller == userName
                                                                    ) {
                                                                        it.copy(status = status)
                                                                    } else {
                                                                        it
                                                                    }
                                                                }

                                                            orders[index] =
                                                                order.copy(
                                                                    items = updated
                                                                )

                                                            notifyUser(
                                                                "Order #${order.id}: ${item.productName} is $status."
                                                            )
                                                        }
                                                    }
                                                ) {
                                                    Text(status)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "Admin" -> {
                        Text(
                            "Admin Panel",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text("Products: ${products.size}")
                        Text("Orders: ${orders.size}")
                        Text("Reviews: ${reviews.size}")
                        Text("Total Stock: ${products.sumOf { it.stock }}")

                        products.toList().forEach { product ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(product.name)
                                    Text("Seller: ${product.seller}")
                                    Text("Rs. ${product.price}")
                                    Text("Stock: ${product.stock}")

                                    OutlinedButton(
                                        onClick = {
                                            products.removeAll {
                                                it.id == product.id
                                            }
                                            wishlist.remove(product.id)
                                            cart.removeAll {
                                                it.id == product.id
                                            }
                                            notifyUser(
                                                "Admin removed ${product.name}."
                                            )
                                        }
                                    ) {
                                        Text("Remove Product")
                                    }
                                }
                            }
                        }

                        Text("All Orders")
                        orders.forEach { order ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("Order #${order.id}")
                                    Text("Customer: ${order.customer}")
                                    Text("Total: Rs. ${order.total}")
                                    order.items.forEach {
                                        Text(
                                            "${it.productName} x ${it.quantity}: ${it.status}"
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
}
