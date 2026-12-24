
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
        Product("Smart Watch", 2500, "Electronics", "Smart digital watch with useful everyday features."),
        Product("Wireless Headphones", 1800, "Electronics", "Enjoy music with wireless headphones."),
        Product("Ladies Handbag", 2000, "Fashion", "Stylish handbag for everyday use."),
        Product("Sports Shoes", 3200, "Fashion", "Comfortable shoes for daily activities."),
        Product("Home Decor", 1500, "Home", "Beautiful decoration for your home."),
        Product("Beauty Kit", 1200, "Beauty", "A collection of beauty products.")
    )

    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var cart by remember { mutableStateOf(mapOf<String, Int>()) }
    var showCart by remember { mutableStateOf(false) }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }

    val categories = listOf("All", "Electronics", "Fashion", "Home", "Beauty")
    val cartProducts = products.filter { (cart[it.name] ?: 0) > 0 }
    val cartCount = cart.values.sum()
    val total = cartProducts.sumOf { it.price * (cart[it.name] ?: 0) }

    val filteredProducts = products.filter {
        (selectedCategory == "All" || it.category == selectedCategory) &&
        it.name.contains(search, ignoreCase = true)
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("AWAISTAG", fontSize = 25.sp, fontWeight = FontWeight.Bold)

                Button(onClick = {
                    selectedProduct = null
                    showCart = !showCart
                }) {
                    Text(if (showCart) "Back" else "Cart ($cartCount)")
                }
            }

            Spacer(Modifier.height(14.dp))

            when {
                selectedProduct != null -> {
                    val product = selectedProduct!!

                    TextButton(onClick = {
                        selectedProduct = null
                    }) {
                        Text("← Back to Products")
                    }

                    Spacer(Modifier.height(16.dp))

                    Text(
                        product.name,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Category: ${product.category}")
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Rs. ${product.price}",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(16.dp))
                    Text("Product Description", fontWeight = FontWeight.Bold)
                    Text(product.description)
                    Spacer(Modifier.height(24.dp))

                    Button(
                        onClick = {
                            val quantity = cart[product.name] ?: 0
                            cart = cart + (product.name to quantity + 1)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Add to Cart")
                    }
                }

                showCart -> {
                    Text(
                        "My Shopping Cart",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )

                    if (cartProducts.isEmpty()) {
                        Text("Your cart is empty.")
                    } else {
                        LazyColumn(modifier = Modifier.weight(1f)) {
                            items(cartProducts) { product ->
                                val quantity = cart[product.name] ?: 0

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp)
                                ) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text(product.name, fontWeight = FontWeight.Bold)
                                        Text("Rs. ${product.price}")
                                        Text("Quantity: $quantity")

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Button(onClick = {
                                                cart = if (quantity <= 1) {
                                                    cart - product.name
                                                } else {
                                                    cart + (product.name to quantity - 1)
                                                }
                                            }) { Text("-") }

                                            Button(
                                                onClick = {
                                                    cart = cart + (product.name to quantity + 1)
                                                },
                                                modifier = Modifier.padding(start = 8.dp)
                                            ) { Text("+") }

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
                            "Total Bill: Rs. $total",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                else -> {
                    Text("Welcome to Awaistag!", fontSize = 20.sp)

                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text("Search products") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))
                    Text("Categories", fontWeight = FontWeight.Bold)

                    Row(modifier = Modifier.fillMaxWidth()) {
                        categories.forEach { category ->
                            TextButton(onClick = {
                                selectedCategory = category
                            }) {
                                Text(
                                    if (selectedCategory == category)
                                        "✓ $category"
                                    else category
                                )
                            }
                        }
                    }

                    Text(
                        "Popular Products",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )

                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(filteredProducts) { product ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                            ) {
                                Column(Modifier.padding(14.dp)) {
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
                                    Text(
                                        "Rs. ${product.price}",
                                        fontWeight = FontWeight.Bold
                                    )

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
                }
            }
        }
    }
}
