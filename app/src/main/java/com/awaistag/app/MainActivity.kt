
package com.awaistag.app

import android.os.Bundle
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
                    )?.use { BitmapFactory.decodeStream(it) }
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
                .height(170.dp),
            contentScale = ContentScale.Crop
        )
    } else {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(90.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("No Product Image")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AwaistagApp() {
    val products = remember {
        mutableStateListOf(
            Product(1, "Smart Watch", 2500, "Electronics", "Awaistag Store", 15),
            Product(2, "Shoes", 3500, "Fashion", "Awaistag Store", 20),
            Product(3, "Headphones", 1800, "Electronics", "Awaistag Store", 12)
        )
    }

    val reviews = remember { mutableStateListOf<ProductReview>() }
    val orders = remember { mutableStateListOf<DemoOrder>() }
    val cart = remember { mutableStateListOf<Product>() }
    val notifications = remember { mutableStateListOf<AppNotification>() }

    var userName by remember { mutableStateOf("Customer") }
    var email by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("Customer") }
    var loggedIn by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf("Home") }

    var newProductName by remember { mutableStateOf("") }
    var newProductPrice by remember { mutableStateOf("") }
    var newProductCategory by remember { mutableStateOf("") }
    var newProductStock by remember { mutableStateOf("10") }
    var selectedImageUri by remember { mutableStateOf<String?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    var reviewProductId by remember { mutableIntStateOf(-1) }
    var reviewRating by remember { mutableIntStateOf(5) }
    var reviewComment by remember { mutableStateOf("") }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        selectedImageUri = uri?.toString()
    }

    fun addNotification(message: String) {
        notifications.add(
            0,
            AppNotification(
                id = (notifications.maxOfOrNull { it.id } ?: 0) + 1,
                message = message,
                time = "Just now"
            )
        )
    }

    val categories = listOf("All") + products.map {
        it.category
    }.distinct()

    val filteredProducts = products.filter { product ->
        product.name.contains(searchQuery, ignoreCase = true) &&
            (selectedCategory == "All" ||
                product.category == selectedCategory)
    }

    val customerOrders = orders.filter { it.customer == userName }
    val sellerProducts = products.filter { it.seller == userName }
    val sellerOrders = orders.filter { order ->
        order.items.any { it.seller == userName }
    }

    val unreadCount = notifications.size

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Awaistag Shopping") },
                actions = {
                    if (loggedIn) {
                        TextButton(onClick = { page = "Notifications" }) {
                            Text("Alerts ($unreadCount)")
                        }
                    }
                }
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            if (!loggedIn) {
                Text(
                    "Welcome to Awaistag",
                    style = MaterialTheme.typography.headlineSmall
                )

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

                Text("Select Account Type")

                listOf("Customer", "Seller", "Admin").forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = role == item,
                            onClick = { role = item }
                        )
                        Text(item)
                    }
                }

                Button(
                    onClick = {
                        loggedIn = true
                        page = "Dashboard"
                        addNotification("Welcome to Awaistag, $userName!")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Login / Continue")
                }

                Text("Demo login: real account security abhi connected nahi hai.")

            } else {

                Text("Welcome, $userName ($role)")

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = { page = "Dashboard" }) {
                        Text("Dashboard")
                    }
                    Button(onClick = { page = "Home" }) {
                        Text("Home")
                    }
                    Button(onClick = { page = "Profile" }) {
                        Text("Profile")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = { page = "Orders" }) {
                        Text("Orders")
                    }
                    Button(onClick = { page = "Notifications" }) {
                        Text("Alerts ($unreadCount)")
                    }
                }

                if (role == "Seller") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = { page = "Seller" }) {
                            Text("Seller Panel")
                        }
                        Button(onClick = { page = "SellerOrders" }) {
                            Text("Seller Orders")
                        }
                    }
                }

                if (role == "Admin") {
                    Button(onClick = { page = "Admin" }) {
                        Text("Admin Panel")
                    }
                }

                HorizontalDivider()

                when (page) {

                    "Dashboard" -> {
                        Text(
                            "$role Dashboard",
                            style = MaterialTheme.typography.headlineSmall
                        )

                        if (role == "Customer") {
                            val spent = customerOrders.sumOf { it.total }

                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("My Shopping Summary")
                                    Text("My Orders: ${customerOrders.size}")
                                    Text("Cart Items: ${cart.size}")
                                    Text("Total Order Amount: Rs. $spent")
                                    Text("Notifications: $unreadCount")
                                }
                            }

                            Button(
                                onClick = { page = "Home" },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Continue Shopping")
                            }

                            Button(
                                onClick = { page = "Orders" },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("View My Orders")
                            }
                        }

                        if (role == "Seller") {
                            val totalStock = sellerProducts.sumOf { it.stock }
                            val pendingOrders = sellerOrders.count { order ->
                                order.items.any {
                                    it.seller == userName && it.status == "Pending"
                                }
                            }

                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("My Seller Summary")
                                    Text("My Products: ${sellerProducts.size}")
                                    Text("Available Stock: $totalStock")
                                    Text("My Orders: ${sellerOrders.size}")
                                    Text("Pending Orders: $pendingOrders")
                                    Text("Notifications: $unreadCount")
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

                            if (sellerProducts.isEmpty()) {
                                Text("Abhi aapke naam par koi product nahi hai.")
                            }
                        }

                        if (role == "Admin") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("Admin Overview")
                                    Text("Total Products: ${products.size}")
                                    Text("Total Orders: ${orders.size}")
                                    Text("Total Stock: ${products.sumOf { it.stock }}")
                                    Text("Total Reviews: ${reviews.size}")
                                    Text("Notifications: $unreadCount")
                                }
                            }

                            Button(
                                onClick = { page = "Admin" },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Open Admin Panel")
                            }
                        }
                    }

                    "Home" -> {
                        Text(
                            "Products",
                            style = MaterialTheme.typography.headlineSmall
                        )

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Search Products") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Categories")

                        categories.forEach { category ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = selectedCategory == category,
                                    onClick = { selectedCategory = category }
                                )
                                Text(category)
                            }
                        }

                        Text("Available Products: ${filteredProducts.size}")

                        filteredProducts.forEach { product ->
                            val productReviews = reviews.filter {
                                it.productId == product.id
                            }

                            val averageRating =
                                if (productReviews.isNotEmpty()) {
                                    productReviews.map { it.rating }.average()
                                } else {
                                    0.0
                                }

                            val cartQuantity = cart.count {
                                it.id == product.id
                            }

                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ProductPhoto(product.imageUri)

                                    Text(
                                        product.name,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text("Category: ${product.category}")
                                    Text("Seller: ${product.seller}")
                                    Text("Price: Rs. ${product.price}")
                                    Text("Stock: ${product.stock}")

                                    Text(
                                        if (productReviews.isEmpty()) {
                                            "No ratings yet"
                                        } else {
                                            "Rating: %.1f / 5 (%d reviews)".format(
                                                averageRating,
                                                productReviews.size
                                            )
                                        }
                                    )

                                    Button(
                                        enabled = product.stock > cartQuantity,
                                        onClick = {
                                            if (product.stock > cartQuantity) {
                                                cart.add(product)
                                            }
                                        }
                                    ) {
                                        Text(
                                            if (product.stock <= cartQuantity) {
                                                "Stock Limit Reached"
                                            } else {
                                                "Add to Cart"
                                            }
                                        )
                                    }

                                    Button(onClick = {
                                        reviewProductId = product.id
                                        reviewRating = 5
                                        reviewComment = ""
                                        page = "Review"
                                    }) {
                                        Text("Write Review")
                                    }

                                    productReviews.forEach { review ->
                                        HorizontalDivider()
                                        Text(
                                            "${review.customer}: ${"⭐".repeat(review.rating)}"
                                        )
                                        Text(review.comment)
                                    }
                                }
                            }
                        }

                        HorizontalDivider()

                        Text("Cart: ${cart.size} items")
                        Text("Total: Rs. ${cart.sumOf { it.price }}")

                        Button(
                            onClick = {
                                if (cart.isNotEmpty()) {
                                    val quantities = cart.groupingBy {
                                        it.id
                                    }.eachCount()

                                    val stockAvailable = quantities.all {
                                            (id, quantity) ->
                                        val current = products.find {
                                            it.id == id
                                        }
                                        current != null &&
                                            current.stock >= quantity
                                    }

                                    if (stockAvailable) {
                                        val orderItems = quantities.mapNotNull {
                                                (id, quantity) ->
                                            val current = products.find {
                                                it.id == id
                                            }

                                            current?.let {
                                                OrderItem(
                                                    productId = it.id,
                                                    productName = it.name,
                                                    seller = it.seller,
                                                    quantity = quantity,
                                                    price = it.price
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
                                                id = orderId,
                                                customer = userName,
                                                address = address,
                                                items = orderItems,
                                                total = cart.sumOf { it.price }
                                            )
                                        )

                                        addNotification(
                                            "Your order #$orderId has been placed."
                                        )

                                        cart.clear()
                                        page = "Orders"
                                    } else {
                                        addNotification(
                                            "Order not placed: stock is unavailable."
                                        )
                                    }
                                }
                            },
                            enabled = cart.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Place Demo Order")
                        }
                    }

                    "Review" -> {
                        Text(
                            "Product Review",
                            style = MaterialTheme.typography.headlineSmall
                        )

                        val product = products.find {
                            it.id == reviewProductId
                        }

                        Text("Product: ${product?.name ?: "Product"}")
                        Text("Select Rating")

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

                        Text("Your rating: $reviewRating / 5")

                        OutlinedTextField(
                            value = reviewComment,
                            onValueChange = { reviewComment = it },
                            label = { Text("Write your review") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3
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
                                    addNotification(
                                        "Your review for ${product.name} was added."
                                    )
                                    page = "Home"
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Submit Review")
                        }

                        OutlinedButton(onClick = { page = "Home" }) {
                            Text("Cancel")
                        }
                    }

                    "Profile" -> {
                        Text(
                            "My Profile",
                            style = MaterialTheme.typography.headlineSmall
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
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )

                        Button(
                            onClick = {
                                addNotification("Your profile details were updated.")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Profile")
                        }

                        OutlinedButton(
                            onClick = {
                                loggedIn = false
                                page = "Home"
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Logout")
                        }
                    }

                    "Orders" -> {
                        Text(
                            "My Order History",
                            style = MaterialTheme.typography.headlineSmall
                        )

                        if (customerOrders.isEmpty()) {
                            Text("Abhi koi order nahi hai.")
                        }

                        customerOrders.forEach { order ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("Order #${order.id}")
                                    Text("Total: Rs. ${order.total}")
                                    Text("Address: ${order.address}")

                                    order.items.forEach { item ->
                                        HorizontalDivider()
                                        Text("${item.productName} x ${item.quantity}")
                                        Text("Seller: ${item.seller}")
                                        Text("Status: ${item.status}")
                                    }
                                }
                            }
                        }
                    }

                    "Notifications" -> {
                        Text(
                            "Notifications",
                            style = MaterialTheme.typography.headlineSmall
                        )

                        if (notifications.isEmpty()) {
                            Text("Abhi koi notification nahi hai.")
                        }

                        Button(
                            onClick = { notifications.clear() },
                            enabled = notifications.isNotEmpty()
                        ) {
                            Text("Clear All Notifications")
                        }

                        notifications.forEach { notification ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(notification.message)
                                    Text(
                                        notification.time,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    "Seller" -> {
                        Text(
                            "Seller Product Panel",
                            style = MaterialTheme.typography.headlineSmall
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
                            label = { Text("Stock Quantity") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = { imagePicker.launch("image/*") },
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
                                    val newId =
                                        (products.maxOfOrNull { it.id } ?: 0) + 1

                                    products.add(
                                        Product(
                                            id = newId,
                                            name = newProductName.trim(),
                                            price = price,
                                            category = newProductCategory.trim(),
                                            seller = userName,
                                            stock = stock,
                                            imageUri = selectedImageUri
                                        )
                                    )

                                    addNotification(
                                        "Your product ${newProductName.trim()} was added."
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

                        if (sellerProducts.isEmpty()) {
                            Text("Aapne abhi koi product add nahi kiya.")
                        }

                        sellerProducts.forEach { product ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    ProductPhoto(product.imageUri)
                                    Text(product.name)
                                    Text("Price: Rs. ${product.price}")
                                    Text("Stock: ${product.stock}")

                                    Row {
                                        Button(
                                            onClick = {
                                                val index = products.indexOfFirst {
                                                    it.id == product.id
                                                }
                                                if (index >= 0) {
                                                    products[index] =
                                                        products[index].copy(
                                                            stock = products[index].stock + 1
                                                        )
                                                }
                                            }
                                        ) {
                                            Text("+ Stock")
                                        }

                                        Spacer(Modifier.width(8.dp))

                                        Button(
                                            onClick = {
                                                val index = products.indexOfFirst {
                                                    it.id == product.id
                                                }
                                                if (index >= 0 &&
                                                    products[index].stock > 0
                                                ) {
                                                    products[index] =
                                                        products[index].copy(
                                                            stock = products[index].stock - 1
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
                                            addNotification(
                                                "Product ${product.name} was removed."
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
                            "Seller Order Management",
                            style = MaterialTheme.typography.headlineSmall
                        )

                        if (sellerOrders.isEmpty()) {
                            Text("Aapke products ka koi order nahi hai.")
                        }

                        sellerOrders.forEach { order ->
                            val myItems = order.items.filter {
                                it.seller == userName
                            }

                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("Order #${order.id}")
                                    Text("Customer: ${order.customer}")
                                    Text("Address: ${order.address}")

                                    myItems.forEach { item ->
                                        HorizontalDivider()
                                        Text("${item.productName} x ${item.quantity}")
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
                                                        val updatedItems =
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

                                                        val index = orders.indexOfFirst {
                                                            it.id == order.id
                                                        }

                                                        if (index >= 0) {
                                                            orders[index] =
                                                                orders[index].copy(
                                                                    items = updatedItems
                                                                )
                                                        }

                                                        addNotification(
                                                            "Order #${order.id}: ${item.productName} is now $status."
                                                        )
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
                            "Admin Dashboard",
                            style = MaterialTheme.typography.headlineSmall
                        )

                        Text("Total Products: ${products.size}")
                        Text("Total Orders: ${orders.size}")
                        Text("Total Stock: ${products.sumOf { it.stock }}")
                        Text("Total Reviews: ${reviews.size}")

                        products.toList().forEach { product ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(product.name)
                                    Text("Seller: ${product.seller}")
                                    Text("Price: Rs. ${product.price}")
                                    Text("Stock: ${product.stock}")

                                    OutlinedButton(
                                        onClick = {
                                            products.removeAll {
                                                it.id == product.id
                                            }
                                            addNotification(
                                                "Admin removed product ${product.name}."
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

                                    order.items.forEach { item ->
                                        Text(
                                            "${item.productName} x ${item.quantity} - ${item.status}"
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
