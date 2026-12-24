
package com.awaistag.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

data class Product(
    val id: Int,
    val name: String,
    val price: Int,
    val category: String,
    val seller: String,
    val stock: Int = 10
)

data class ProductReview(
    val productId: Int,
    val customer: String,
    val rating: Int,
    val comment: String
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
            Product(1, "Smart Watch", 2500, "Electronics", "Awaistag Store", 15),
            Product(2, "Shoes", 3500, "Fashion", "Awaistag Store", 20),
            Product(3, "Headphones", 1800, "Electronics", "Awaistag Store", 12)
        )
    }

    val reviews = remember { mutableStateListOf<ProductReview>() }
    val orders = remember { mutableStateListOf<String>() }
    val cart = remember { mutableStateListOf<Product>() }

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

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    var reviewProductId by remember { mutableIntStateOf(-1) }
    var reviewRating by remember { mutableIntStateOf(5) }
    var reviewComment by remember { mutableStateOf("") }

    val categories = listOf("All") + products.map {
        it.category
    }.distinct()

    val filteredProducts = products.filter { product ->
        product.name.contains(searchQuery, ignoreCase = true) &&
            (selectedCategory == "All" || product.category == selectedCategory)
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Awaistag Shopping") })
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
                    Row {
                        RadioButton(
                            selected = role == item,
                            onClick = { role = item }
                        )
                        Text(item, modifier = Modifier.padding(top = 12.dp))
                    }
                }

                Button(
                    onClick = {
                        loggedIn = true
                        page = "Home"
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Login / Continue")
                }

                Text("Demo login: real account security abhi connected nahi hai.")

            } else {

                Text("Welcome, $userName ($role)")

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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

                    if (role == "Seller") {
                        Button(onClick = { page = "Seller" }) {
                            Text("Seller Panel")
                        }
                    }

                    if (role == "Admin") {
                        Button(onClick = { page = "Admin" }) {
                            Text("Admin")
                        }
                    }
                }

                when (page) {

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
                            Row {
                                RadioButton(
                                    selected = selectedCategory == category,
                                    onClick = { selectedCategory = category }
                                )
                                Text(category, modifier = Modifier.padding(top = 12.dp))
                            }
                        }

                        Text("Available Products: ${filteredProducts.size}")

                        filteredProducts.forEach { product ->

                            val productReviews = reviews.filter {
                                it.productId == product.id
                            }

                            val averageRating = if (productReviews.isNotEmpty()) {
                                productReviews.map { it.rating }.average()
                            } else {
                                0.0
                            }

                            val cartQuantity = cart.count {
                                it.id == product.id
                            }

                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp)) {

                                    Text(
                                        product.name,
                                        style = MaterialTheme.typography.titleMedium
                                    )

                                    Text("Category: ${product.category}")
                                    Text("Seller: ${product.seller}")
                                    Text("Price: Rs. ${product.price}")

                                    Text(
                                        if (product.stock > 0) {
                                            "Stock Available: ${product.stock}"
                                        } else {
                                            "Out of Stock"
                                        }
                                    )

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
                                        Divider()
                                        Text(
                                            "${review.customer}: ${
                                                "⭐".repeat(review.rating)
                                            }"
                                        )
                                        Text(review.comment)
                                    }
                                }
                            }
                        }

                        Divider()

                        Text("Cart: ${cart.size} items")
                        Text("Total: Rs. ${cart.sumOf { it.price }}")

                        Button(
                            onClick = {
                                if (cart.isNotEmpty()) {
                                    val quantities = cart
                                        .groupingBy { it.id }
                                        .eachCount()

                                    var stockAvailable = true

                                    quantities.forEach { (id, quantity) ->
                                        val current = products.find {
                                            it.id == id
                                        }

                                        if (current == null ||
                                            current.stock < quantity
                                        ) {
                                            stockAvailable = false
                                        }
                                    }

                                    if (stockAvailable) {
                                        quantities.forEach { (id, quantity) ->
                                            val index = products.indexOfFirst {
                                                it.id == id
                                            }

                                            if (index >= 0) {
                                                val current = products[index]
                                                products[index] = current.copy(
                                                    stock = current.stock - quantity
                                                )
                                            }
                                        }

                                        orders.add(
                                            "Order of ${cart.size} items - Rs. ${
                                                cart.sumOf { it.price }
                                            }"
                                        )

                                        cart.clear()
                                        page = "Orders"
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

                    "Seller" -> {

                        Text(
                            "Seller Panel",
                            style = MaterialTheme.typography.headlineSmall
                        )

                        Text("Add New Product")

                        OutlinedTextField(
                            value = newProductName,
                            onValueChange = { newProductName = it },
                            label = { Text("Product Name") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = newProductPrice,
                            onValueChange = { newProductPrice = it },
                            label = { Text("Price in Rs.") },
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
                            label = { Text("Available Stock") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                val price = newProductPrice.toIntOrNull()
                                val stock = newProductStock.toIntOrNull()

                                if (
                                    newProductName.isNotBlank() &&
                                    newProductCategory.isNotBlank() &&
                                    price != null && price > 0 &&
                                    stock != null && stock >= 0
                                ) {
                                    products.add(
                                        Product(
                                            (products.maxOfOrNull { it.id } ?: 0) + 1,
                                            newProductName.trim(),
                                            price,
                                            newProductCategory.trim(),
                                            userName,
                                            stock
                                        )
                                    )

                                    newProductName = ""
                                    newProductPrice = ""
                                    newProductCategory = ""
                                    newProductStock = "10"
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Add Product")
                        }

                        Divider()

                        Text("Manage Your Products")

                        products.filter {
                            it.seller == userName
                        }.forEach { product ->

                            var stockInput by remember(product.id) {
                                mutableStateOf(product.stock.toString())
                            }

                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        product.name,
                                        style = MaterialTheme.typography.titleMedium
                                    )

                                    Text("Price: Rs. ${product.price}")
                                    Text("Current Stock: ${product.stock}")

                                    OutlinedTextField(
                                        value = stockInput,
                                        onValueChange = { stockInput = it },
                                        label = { Text("Update Stock") },
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Button(
                                        onClick = {
                                            val newStock = stockInput.toIntOrNull()

                                            if (newStock != null && newStock >= 0) {
                                                val index = products.indexOfFirst {
                                                    it.id == product.id
                                                }

                                                if (index >= 0) {
                                                    products[index] =
                                                        products[index].copy(
                                                            stock = newStock
                                                        )
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Update Stock")
                                    }

                                    Button(onClick = {
                                        products.removeAll {
                                            it.id == product.id
                                        }
                                        cart.removeAll {
                                            it.id == product.id
                                        }
                                    }) {
                                        Text("Delete Product")
                                    }
                                }
                            }
                        }
                    }

                    "Orders" -> {

                        Text(
                            "Order History",
                            style = MaterialTheme.typography.headlineSmall
                        )

                        if (orders.isEmpty()) {
                            Text("Abhi koi order nahi hai.")
                        } else {
                            orders.forEachIndexed { index, order ->
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("Order #${index + 1}")
                                        Text(order)
                                        Text("Status: Demo order placed")
                                    }
                                }
                            }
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
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Details are stored only during this demo session.")

                        Button(onClick = { page = "Home" }) {
                            Text("Save Profile")
                        }
                    }

                    "Admin" -> {

                        Text(
                            "Admin Dashboard",
                            style = MaterialTheme.typography.headlineSmall
                        )

                        Text("Total Products: ${products.size}")
                        Text("Total Demo Orders: ${orders.size}")
                        Text("Total Stock: ${products.sumOf { it.stock }}")

                        products.toList().forEach { product ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(product.name)
                                    Text("Rs. ${product.price}")
                                    Text("Seller: ${product.seller}")
                                    Text("Stock: ${product.stock}")

                                    Button(onClick = {
                                        products.removeAll {
                                            it.id == product.id
                                        }
                                        cart.removeAll {
                                            it.id == product.id
                                        }
                                    }) {
                                        Text("Remove Product")
                                    }
                                }
                            }
                        }

                        Text(
                            "Admin demo hai; real admin security backend se lagani hogi."
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        loggedIn = false
                        page = "Home"
                        cart.clear()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Logout")
                }
            }
        }
    }
}
