
package com.awaistag.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import java.util.UUID

private val Orange = Color(0xFFFF6A00)
private val Background = Color(0xFFF6F6F6)

data class Product(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val price: Double,
    val category: String,
    val seller: String = "Awaistag Seller",
    val stock: Int = 10,
    val rating: Double = 4.5,
    val description: String = "Quality product from Awaistag."
)

data class ShopOrder(
    val id: String = UUID.randomUUID().toString().take(8),
    val productName: String,
    val price: Double,
    val quantity: Int,
    var status: String = "Order Placed"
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AwaistagApp() {
    val products = remember {
        mutableStateListOf(
            Product(name = "Wireless Headphones", price = 2499.0, category = "Electronics"),
            Product(name = "Smart Watch", price = 3999.0, category = "Electronics"),
            Product(name = "Men Casual Shirt", price = 1499.0, category = "Fashion"),
            Product(name = "Ladies Handbag", price = 2199.0, category = "Fashion"),
            Product(name = "Skin Care Set", price = 1799.0, category = "Beauty"),
            Product(name = "Room Decoration Light", price = 999.0, category = "Home"),
            Product(name = "Sports Shoes", price = 2999.0, category = "Fashion"),
            Product(name = "Bluetooth Speaker", price = 1899.0, category = "Electronics")
        )
    }

    val cart = remember { mutableStateMapOf<String, Int>() }
    val wishlist = remember { mutableStateListOf<String>() }
    val orders = remember { mutableStateListOf<ShopOrder>() }
    val reviews = remember { mutableStateListOf<String>() }
    val messages = remember { mutableStateListOf<String>() }

    var page by remember { mutableStateOf("Home") }
    var search by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }
    var role by remember { mutableStateOf("Customer") }
    var customerName by remember { mutableStateOf("Customer") }
    var address by remember { mutableStateOf("") }

    var showAddProduct by remember { mutableStateOf(false) }
    var showReview by remember { mutableStateOf(false) }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }
    var newName by remember { mutableStateOf("") }
    var newPrice by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf("Electronics") }
    var newStock by remember { mutableStateOf("10") }
    var reviewText by remember { mutableStateOf("") }
    var messageText by remember { mutableStateOf("") }
    var coupon by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }

    val categories = listOf(
        "All", "Electronics", "Fashion", "Beauty", "Home", "Sports", "Other"
    )

    val cartCount = cart.values.sum()
    val cartTotal = products.sumOf { product ->
        product.price * (cart[product.id] ?: 0)
    }

    val visibleProducts = products.filter {
        (category == "All" || it.category == category) &&
        it.name.contains(search, ignoreCase = true)
    }

    fun addToCart(product: Product) {
        if (product.stock > 0) {
            cart[product.id] = (cart[product.id] ?: 0) + 1
            notice = "${product.name} added to cart"
        } else {
            notice = "Product is out of stock"
        }
    }

    fun placeOrder() {
        if (cart.isEmpty()) {
            notice = "Your cart is empty"
            return
        }
        if (address.isBlank()) {
            notice = "Please enter your delivery address in Profile"
            page = "Profile"
            return
        }

        cart.forEach { (id, quantity) ->
            val product = products.find { it.id == id }
            if (product != null && product.stock >= quantity) {
                orders.add(
                    ShopOrder(
                        productName = product.name,
                        price = product.price,
                        quantity = quantity
                    )
                )
                val index = products.indexOfFirst { it.id == id }
                if (index >= 0) {
                    products[index] = product.copy(stock = product.stock - quantity)
                }
            }
        }
        cart.clear()
        notice = "Demo order placed successfully"
        page = "Orders"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "AWAISTAG",
                            fontWeight = FontWeight.Black,
                            color = Orange
                        )
                        Text("Your shopping destination", fontSize = 11.sp)
                    }
                },
                actions = {
                    TextButton(onClick = { page = "Cart" }) {
                        Text("🛒 $cartCount", color = Orange)
                    }
                    TextButton(onClick = { page = "Wishlist" }) {
                        Text("♡", color = Orange, fontSize = 22.sp)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                val tabs = listOf(
                    "Home" to "⌂",
                    "Categories" to "▦",
                    "Wishlist" to "♡",
                    "Orders" to "▤",
                    "Profile" to "☺"
                )
                tabs.forEach { (name, symbol) ->
                    NavigationBarItem(
                        selected = page == name,
                        onClick = { page = name },
                        icon = { Text(symbol, fontSize = 19.sp) },
                        label = { Text(name, fontSize = 10.sp) }
                    )
                }
            }
        },
        snackbarHost = {
            if (notice.isNotBlank()) {
                Snackbar(
                    action = {
                        TextButton(onClick = { notice = "" }) {
                            Text("OK")
                        }
                    }
                ) {
                    Text(notice)
                }
            }
        },
        containerColor = Background
    ) { padding ->

        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (page) {
                "Home" -> {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        placeholder = { Text("Search products, brands...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Orange
                        ),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(Modifier.padding(20.dp)) {
                            Text(
                                "WELCOME TO AWAISTAG",
                                color = Color.White,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Discover products. Shop your way.",
                                color = Color.White
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Special deals and new arrivals",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    SectionTitle("Shop by Category")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(categories.filter { it != "All" }) { item ->
                            FilterChip(
                                selected = category == item,
                                onClick = {
                                    category = item
                                    page = "Home"
                                },
                                label = { Text(item) }
                            )
                        }
                    }

                    SectionTitle("Recommended Products")

                    ProductGrid(
                        products = visibleProducts,
                        wishlist = wishlist,
                        onProduct = { selectedProduct = it },
                        onCart = { addToCart(it) },
                        onWishlist = {
                            if (wishlist.contains(it.id)) wishlist.remove(it.id)
                            else wishlist.add(it.id)
                        }
                    )
                }

                "Categories" -> {
                    SectionTitle("All Categories")
                    categories.filter { it != "All" }.forEach { item ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .clickable {
                                    category = item
                                    page = "Home"
                                },
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White
                            )
                        ) {
                            Row(
                                Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("▦  ", color = Orange)
                                Text(
                                    item,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text("›", color = Orange, fontSize = 22.sp)
                            }
                        }
                    }
                }

                "Wishlist" -> {
                    SectionTitle("My Wishlist")
                    val saved = products.filter { wishlist.contains(it.id) }
                    if (saved.isEmpty()) EmptyMessage("Your wishlist is empty")
                    else {
                        ProductGrid(
                            products = saved,
                            wishlist = wishlist,
                            onProduct = { selectedProduct = it },
                            onCart = { addToCart(it) },
                            onWishlist = { wishlist.remove(it.id) }
                        )
                    }
                }

                "Cart" -> {
                    SectionTitle("Shopping Cart")
                    if (cart.isEmpty()) {
                        EmptyMessage("Your cart is empty")
                    } else {
                        LazyColumn(Modifier.weight(1f)) {
                            items(cart.keys.toList()) { id ->
                                val product = products.find { it.id == id }
                                if (product != null) {
                                    Card(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 5.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = Color.White
                                        )
                                    ) {
                                        Column(Modifier.padding(14.dp)) {
                                            Text(product.name, fontWeight = FontWeight.Bold)
                                            Text("Rs. ${product.price}")
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("Quantity: ${cart[id] ?: 0}")
                                                Spacer(Modifier.weight(1f))
                                                TextButton(onClick = {
                                                    val count = cart[id] ?: 0
                                                    if (count <= 1) cart.remove(id)
                                                    else cart[id] = count - 1
                                                }) { Text("−") }
                                                TextButton(onClick = {
                                                    addToCart(product)
                                                }) { Text("+") }
                                                TextButton(onClick = {
                                                    cart.remove(id)
                                                }) { Text("Remove", color = Color.Red) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Card(
                            Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White
                            )
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text("Subtotal: Rs. ${"%.2f".format(cartTotal)}")
                                Text("Delivery charges: Calculated by seller")
                                Text(
                                    "Total: Rs. ${"%.2f".format(cartTotal)}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp
                                )
                                Button(
                                    onClick = { page = "Checkout" },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Orange
                                    )
                                ) {
                                    Text("Proceed to Checkout")
                                }
                            }
                        }
                    }
                }

                "Checkout" -> {
                    SectionTitle("Checkout")
                    Card(
                        Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Delivery Address", fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = address,
                                onValueChange = { address = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Enter your full address") }
                            )
                            Spacer(Modifier.height(12.dp))
                            Text("Order Summary", fontWeight = FontWeight.Bold)
                            Text("Items: $cartCount")
                            Text("Total: Rs. ${"%.2f".format(cartTotal)}")
                            Spacer(Modifier.height(12.dp))
                            Text("Payment method: Add your payment method here")
                            Text(
                                "Payment integration is not connected in this demo.",
                                color = Color.Gray,
                                fontSize = 12.sp
                            )
                            Button(
                                onClick = { placeOrder() },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Orange
                                )
                            ) {
                                Text("Place Demo Order")
                            }
                        }
                    }
                }

                "Orders" -> {
                    SectionTitle("My Orders")
                    if (orders.isEmpty()) {
                        EmptyMessage("You have no orders yet")
                    } else {
                        LazyColumn {
                            items(orders.reversed()) { order ->
                                Card(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 5.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = Color.White
                                    )
                                ) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text("Order #${order.id}", color = Orange)
                                        Text(
                                            order.productName,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text("Quantity: ${order.quantity}")
                                        Text("Total: Rs. ${order.price * order.quantity}")
                                        Text(
                                            "Status: ${order.status}",
                                            color = Color(0xFF16834A)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                "Profile" -> {
                    SectionTitle("My Account")
                    Card(
                        Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Customer Profile", fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = customerName,
                                onValueChange = { customerName = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Your name") }
                            )
                            OutlinedTextField(
                                value = address,
                                onValueChange = { address = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Delivery address") }
                            )
                            Spacer(Modifier.height(12.dp))
                            Text("Account type", fontWeight = FontWeight.Bold)
                            listOf("Customer", "Seller", "Admin").forEach {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(
                                        selected = role == it,
                                        onClick = { role = it }
                                    )
                                    Text(it)
                                }
                            }
                            Text(
                                "Demo role selection only. Real account verification is not connected.",
                                fontSize = 11.sp,
                                color = Color.Gray
                            )
                            Button(
                                onClick = { notice = "Profile updated on this screen" },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Orange
                                )
                            ) {
                                Text("Save Profile")
                            }
                        }
                    }

                    MenuCard("Seller Center") { page = "Seller" }
                    MenuCard("Admin Dashboard") { page = "Admin" }
                    MenuCard("Chat Support") { page = "Chat" }
                    MenuCard("Offers & Coupons") { page = "Offers" }
                }

                "Seller" -> {
                    SectionTitle("Seller Center")
                    Button(
                        onClick = {
                            newName = ""
                            newPrice = ""
                            newStock = "10"
                            showAddProduct = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Orange
                        )
                    ) {
                        Text("+ Add New Product")
                    }

                    Text(
                        "Your listed products: ${products.count { it.seller == customerName }}",
                        modifier = Modifier.padding(14.dp)
                    )
                    Text(
                        "Seller order management",
                        modifier = Modifier.padding(horizontal = 14.dp),
                        fontWeight = FontWeight.Bold
                    )

                    LazyColumn {
                        items(products.filter { it.seller == customerName }) { product ->
                            Card(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color.White
                                )
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(product.name, fontWeight = FontWeight.Bold)
                                    Text("Rs. ${product.price} • Stock: ${product.stock}")
                                    TextButton(onClick = {
                                        products.remove(product)
                                    }) {
                                        Text("Delete Product", color = Color.Red)
                                    }
                                }
                            }
                        }
                    }
                    TextButton(onClick = { page = "Orders" }) {
                        Text("View Orders")
                    }
                }

                "Admin" -> {
                    SectionTitle("Admin Dashboard")
                    val revenue = orders.sumOf { it.price * it.quantity }
                    DashboardCard("Total Products", products.size.toString())
                    DashboardCard("Total Orders", orders.size.toString())
                    DashboardCard("Total Wishlist Items", wishlist.size.toString())
                    DashboardCard("Demo Order Value", "Rs. $revenue")
                    DashboardCard("Reviews", reviews.size.toString())

                    Text(
                        "Product Management",
                        modifier = Modifier.padding(14.dp),
                        fontWeight = FontWeight.Bold
                    )
                    LazyColumn {
                        items(products.toList()) { product ->
                            Card(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color.White
                                )
                            ) {
                                Row(
                                    Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(product.name, fontWeight = FontWeight.Bold)
                                        Text("Rs. ${product.price} • ${product.seller}")
                                    }
                                    TextButton(onClick = {
                                        products.remove(product)
                                    }) {
                                        Text("Delete", color = Color.Red)
                                    }
                                }
                            }
                        }
                    }
                }

                "Offers" -> {
                    SectionTitle("Offers & Coupons")
                    Card(
                        Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Special Shopping Offers", fontWeight = FontWeight.Bold)
                            Text("Add your own promotional campaigns here.")
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(
                                value = coupon,
                                onValueChange = { coupon = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Enter coupon code") }
                            )
                            Button(
                                onClick = {
                                    notice = if (coupon.isBlank()) {
                                        "Enter a coupon code"
                                    } else {
                                        "Demo coupon entered: $coupon"
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Orange
                                )
                            ) {
                                Text("Apply Coupon")
                            }
                            Text(
                                "Coupon validation and discount calculation need backend rules.",
                                fontSize = 11.sp,
                                color = Color.Gray
                            )
                        }
                    }
                }

                "Chat" -> {
                    SectionTitle("Awaistag Chat")
                    LazyColumn(Modifier.weight(1f)) {
                        items(messages) { message ->
                            Card(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color.White
                                )
                            ) {
                                Text(message, Modifier.padding(14.dp))
                            }
                        }
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = messageText,
                            onValueChange = { messageText = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Write a message") }
                        )
                        Button(
                            onClick = {
                                if (messageText.isNotBlank()) {
                                    messages.add("$customerName: $messageText")
                                    messageText = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Orange
                            )
                        ) {
                            Text("Send")
                        }
                    }
                    Text(
                        "Local demo chat. Messages are not sent to another user.",
                        Modifier.padding(12.dp),
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }

                else -> {
                    SectionTitle("Awaistag")
                    EmptyMessage("Select a section")
                }
            }
        }
    }

    if (showAddProduct) {
        AlertDialog(
            onDismissRequest = { showAddProduct = false },
            title = { Text("Add New Product") },
            text = {
                Column {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Product name") }
                    )
                    OutlinedTextField(
                        value = newPrice,
                        onValueChange = { newPrice = it },
                        label = { Text("Price (Rs.)") }
                    )
                    OutlinedTextField(
                        value = newCategory,
                        onValueChange = { newCategory = it },
                        label = { Text("Category") }
                    )
                    OutlinedTextField(
                        value = newStock,
                        onValueChange = { newStock = it },
                        label = { Text("Stock quantity") }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val price = newPrice.toDoubleOrNull()
                    val stock = newStock.toIntOrNull()
                    if (newName.isNotBlank() && price != null &&
                        price >= 0 && stock != null && stock >= 0
                    ) {
                        products.add(
                            Product(
                                name = newName,
                                price = price,
                                category = newCategory.ifBlank { "Other" },
                                seller = customerName,
                                stock = stock
                            )
                        )
                        showAddProduct = false
                        notice = "Product added"
                    } else {
                        notice = "Enter valid product details"
                    }
                }) {
                    Text("Add Product", color = Orange)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddProduct = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    selectedProduct?.let { product ->
        AlertDialog(
            onDismissRequest = { selectedProduct = null },
            title = { Text(product.name) },
            text = {
                Column {
                    Text("Category: ${product.category}")
                    Text("Price: Rs. ${product.price}")
                    Text("Seller: ${product.seller}")
                    Text("Stock: ${product.stock}")
                    Text("Rating: ⭐ ${product.rating}")
                    Spacer(Modifier.height(8.dp))
                    Text(product.description)
                    Spacer(Modifier.height(8.dp))
                    Text("Customer Reviews", fontWeight = FontWeight.Bold)
                    reviews.takeLast(5).forEach { Text("• $it") }
                    TextButton(onClick = {
                        showReview = true
                    }) {
                        Text("Write a Review")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    addToCart(product)
                    selectedProduct = null
                }) {
                    Text("Add to Cart", color = Orange)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedProduct = null }) {
                    Text("Close")
                }
            }
        )
    }

    if (showReview) {
        AlertDialog(
            onDismissRequest = { showReview = false },
            title = { Text("Write a Review") },
            text = {
                OutlinedTextField(
                    value = reviewText,
                    onValueChange = { reviewText = it },
                    label = { Text("Your review") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (reviewText.isNotBlank()) {
                        reviews.add("$customerName: $reviewText")
                        reviewText = ""
                        showReview = false
                        notice = "Review added"
                    }
                }) {
                    Text("Submit", color = Orange)
                }
            },
            dismissButton = {
                TextButton(onClick = { showReview = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun SectionTitle(title: String) {
    Text(
        title,
        modifier = Modifier.padding(start = 14.dp, top = 14.dp, bottom = 8.dp),
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
fun EmptyMessage(message: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(35.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(message, color = Color.Gray)
    }
}

@Composable
fun MenuCard(title: String, onClick: () -> Unit) {
    Card(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Text("›", color = Orange, fontSize = 22.sp)
        }
    }
}

@Composable
fun DashboardCard(title: String, value: String) {
    Card(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, Modifier.weight(1f))
            Text(value, color = Orange, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ProductGrid(
    products: List<Product>,
    wishlist: List<String>,
    onProduct: (Product) -> Unit,
    onCart: (Product) -> Unit,
    onWishlist: (Product) -> Unit
) {
    if (products.isEmpty()) {
        EmptyMessage("No products found")
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(products, key = { it.id }) { product ->
            Card(
                Modifier
                    .fillMaxWidth()
                    .clickable { onProduct(product) },
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(Modifier.padding(10.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(105.dp)
                            .background(Color(0xFFFFF0E5), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("🛍️", fontSize = 42.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        product.name,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        minLines = 2
                    )
                    Text(
                        "Rs. ${product.price}",
                        color = Orange,
                        fontWeight = FontWeight.Bold
                    )
                    Text("⭐ ${product.rating}  •  ${product.category}", fontSize = 10.sp)
                    Text("Stock: ${product.stock}", fontSize = 11.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onWishlist(product) }) {
                            Text(
                                if (wishlist.contains(product.id)) "♥" else "♡",
                                color = Orange
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Button(
                            onClick = { onCart(product) },
                            contentPadding = PaddingValues(
                                horizontal = 10.dp,
                                vertical = 5.dp
                            ),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Orange
                            )
                        ) {
                            Text("Add", fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}
