
package com.awaistag.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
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
    val description: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AwaistagApp() }
    }
}

@Composable
fun AwaistagApp() {
    val products = listOf(
        Product("Smart Watch", 2500, "Electronics", "Smart digital watch."),
        Product("Wireless Headphones", 1800, "Electronics", "Wireless sound."),
        Product("Ladies Handbag", 2000, "Fashion", "Stylish handbag."),
        Product("Sports Shoes", 3200, "Fashion", "Comfortable shoes."),
        Product("Home Decor", 1500, "Home", "Beautiful home decor."),
        Product("Beauty Kit", 1200, "Beauty", "Beauty products.")
    )

    var isLoggedIn by remember { mutableStateOf(false) }
    var isSignup by remember { mutableStateOf(false) }
    var userName by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    var search by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }
    var cart by remember { mutableStateOf(mapOf<String, Int>()) }
    var showCart by remember { mutableStateOf(false) }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }

    val categories = listOf("All", "Electronics", "Fashion", "Home", "Beauty")
    val cartProducts = products.filter { (cart[it.name] ?: 0) > 0 }
    val total = cartProducts.sumOf { it.price * (cart[it.name] ?: 0) }
    val count = cart.values.sum()

    val filtered = products.filter {
        (category == "All" || it.category == category) &&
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
                Spacer(Modifier.height(45.dp))

                Text(
                    "AWAISTAG",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    if (isSignup) "Create Your Account" else "Customer Login",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(20.dp))

                if (isSignup) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Full Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Address") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                if (message.isNotEmpty()) {
                    Text(message, color = MaterialTheme.colorScheme.error)
                }

                Button(
                    onClick = {
                        if (email.isBlank() || password.isBlank() ||
                            (isSignup && name.isBlank())
                        ) {
                            message = "Please fill all fields."
                        } else if (password.length < 6) {
                            message = "Password must be at least 6 characters."
                        } else {
                            userName = if (isSignup) name else email.substringBefore("@")
                            isLoggedIn = true
                            message = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isSignup) "Create Account" else "Login")
                }

                TextButton(
                    onClick = {
                        isSignup = !isSignup
                        message = ""
                    }
                ) {
                    Text(
                        if (isSignup)
                            "Already have an account? Login"
                        else
                            "New customer? Create Account"
                    )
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
                        selectedProduct = null
                    }) {
                        Text(if (showCart) "Back" else "Cart ($count)")
                    }
                }

                Text("Welcome, $userName!")

                Spacer(Modifier.height(12.dp))

                if (selectedProduct != null) {
                    val product = selectedProduct!!

                    TextButton(onClick = { selectedProduct = null }) {
                        Text("← Back")
                    }

                    Text(product.name, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text(product.category)
                    Text("Rs. ${product.price}", fontSize = 22.sp)
                    Text(product.description)

                    Button(onClick = {
                        val quantity = cart[product.name] ?: 0
                        cart = cart + (product.name to quantity + 1)
                    }) {
                        Text("Add to Cart")
                    }

                } else if (showCart) {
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
                                            }) { Text("-") }

                                            Button(onClick = {
                                                cart = cart + (product.name to quantity + 1)
                                            }) { Text("+") }

                                            TextButton(onClick = {
                                                cart = cart - product.name
                                            }) { Text("Remove") }
                                        }
                                    }
                                }
                            }
                        }

                        Text(
                            "Total Bill: Rs. $total",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                } else {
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
                                    Text(
                                        product.name,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable {
                                            selectedProduct = product
                                        }
                                    )
                                    Text(product.category)
                                    Text(product.description)
                                    Text("Rs. ${product.price}")

                                    TextButton(onClick = {
                                        selectedProduct = product
                                    }) {
                                        Text("View Details")
                                    }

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

                    TextButton(onClick = {
                        isLoggedIn = false
                        showCart = false
                        selectedProduct = null
                    }) {
                        Text("Logout")
                    }
                }
            }
        }
    }
}
