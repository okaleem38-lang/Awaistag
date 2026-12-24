
package com.awaistag.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class Product(
    val name: String,
    val price: Int,
    val category: String,
    val description: String,
    val seller: String = "Awaistag"
)

@Composable
fun AwaistagApp() {
    var products by remember {
        mutableStateOf(
            listOf(
                Product("Smart Watch", 2500, "Electronics", "Smart digital watch."),
                Product("Wireless Headphones", 1800, "Electronics", "Wireless sound."),
                Product("Ladies Handbag", 2000, "Fashion", "Stylish handbag."),
                Product("Sports Shoes", 3200, "Fashion", "Comfortable shoes."),
                Product("Home Decor", 1500, "Home", "Beautiful home decor."),
                Product("Beauty Kit", 1200, "Beauty", "Beauty products.")
            )
        )
    }

    var isLoggedIn by remember { mutableStateOf(false) }
    var isSeller by remember { mutableStateOf(false) }
    var isSignup by remember { mutableStateOf(false) }

    var userName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    var newProductName by remember { mutableStateOf("") }
    var newProductPrice by remember { mutableStateOf("") }
    var newProductCategory by remember { mutableStateOf("Electronics") }
    var newProductDescription by remember { mutableStateOf("") }
    var sellerMessage by remember { mutableStateOf("") }

    var search by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }
    var cart by remember { mutableStateOf(mapOf<String, Int>()) }
    var showCart by remember { mutableStateOf(false) }
    var showSellerPanel by remember { mutableStateOf(false) }

    val categories = listOf("All", "Electronics", "Fashion", "Home", "Beauty")
    val cartProducts = products.filter { (cart[it.name] ?: 0) > 0 }
    val total = cartProducts.sumOf { it.price * (cart[it.name] ?: 0) }

    val filtered = products.filter {
        (category == "All" || category == it.category) &&
        it.name.contains(search, ignoreCase = true)
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            if (!isLoggedIn) {
                Text(
                    "AWAISTAG",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold
                )

                Text("Customer / Seller Login", fontSize = 22.sp)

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
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = !isSeller,
                        onClick = { isSeller = false }
                    )
                    Text("Customer")

                    RadioButton(
                        selected = isSeller,
                        onClick = { isSeller = true }
                    )
                    Text("Seller")
                }

                Button(
                    onClick = {
                        if (userName.isBlank() || email.isBlank() ||
                            password.length < 6
                        ) {
                            sellerMessage = "Fill all fields. Password needs 6 characters."
                        } else {
                            isLoggedIn = true
                            sellerMessage = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Login")
                }

                if (sellerMessage.isNotEmpty()) {
                    Text(sellerMessage)
                }

            } else if (showSellerPanel && isSeller) {
                Text(
                    "Seller Dashboard",
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold
                )

                Text("Welcome, $userName")

                Spacer(Modifier.height(12.dp))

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
                    value = newProductDescription,
                    onValueChange = { newProductDescription = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        val price = newProductPrice.toIntOrNull()

                        if (newProductName.isBlank() ||
                            price == null || price <= 0 ||
                            newProductCategory.isBlank()
                        ) {
                            sellerMessage = "Enter valid product details."
                        } else {
                            products = products + Product(
                                name = newProductName,
                                price = price,
                                category = newProductCategory,
                                description = newProductDescription,
                                seller = userName
                            )

                            sellerMessage = "Product added successfully!"
                            newProductName = ""
                            newProductPrice = ""
                            newProductDescription = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Add Product")
                }

                Text(sellerMessage)

                Text("My Products", fontWeight = FontWeight.Bold)

                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(products.filter { it.seller == userName }) { product ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Text(product.name, fontWeight = FontWeight.Bold)
                                Text("Rs. ${product.price}")
                                Text(product.category)
                            }
                        }
                    }
                }

                TextButton(onClick = {
                    showSellerPanel = false
                }) {
                    Text("Back")
                }

            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("AWAISTAG", fontSize = 24.sp, fontWeight = FontWeight.Bold)

                    TextButton(onClick = {
                        showCart = !showCart
                    }) {
                        Text(if (showCart) "Back" else "Cart (${cart.values.sum()})")
                    }
                }

                if (isSeller) {
                    Button(onClick = {
                        showSellerPanel = true
                    }) {
                        Text("Seller Dashboard")
                    }
                }

                if (showCart) {
                    Text("My Shopping Cart", fontSize = 22.sp)

                    if (cartProducts.isEmpty()) {
                        Text("Your cart is empty.")
                    } else {
                        LazyColumn(modifier = Modifier.weight(1f)) {
                            items(cartProducts) { product ->
                                val quantity = cart[product.name] ?: 0

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 5.dp)
                                ) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text(product.name, fontWeight = FontWeight.Bold)
                                        Text("Rs. ${product.price}")
                                        Text("Quantity: $quantity")

                                        Row {
                                            Button(onClick = {
                                                cart = if (quantity <= 1) {
                                                    cart - product.name
                                                } else {
                                                    cart + (product.name to quantity - 1)
                                                }
                                            }) {
                                                Text("-")
                                            }

                                            Button(onClick = {
                                                cart = cart + (product.name to quantity + 1)
                                            }) {
                                                Text("+")
                                            }

                                            TextButton(onClick = {
                                                cart = cart - product.name
                                            }) {
                                                Text("Remove")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Text(
                            "Total: Rs. $total",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                } else {
                    Text("Welcome, $userName")

                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text("Search products") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row {
                        categories.forEach {
                            TextButton(onClick = { category = it }) {
                                Text(if (category == it) "✓ $it" else it)
                            }
                        }
                    }

                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(filtered) { product ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp)
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(product.name, fontWeight = FontWeight.Bold)
                                    Text(product.category)
                                    Text(product.description)
                                    Text("Rs. ${product.price}")

                                    Button(onClick = {
                                        val quantity = cart[product.name] ?: 0
                                        cart = cart + (product.name to quantity + 1)
                                    }) {
                                        Text("Add to Cart")
                                    }
                                }
                            }
                        }
                    }
                }

                TextButton(onClick = {
                    isLoggedIn = false
                    showCart = false
                    showSellerPanel = false
                }) {
                    Text("Logout")
                }
            }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AwaistagApp() }
    }
}
