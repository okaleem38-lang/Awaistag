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
        setContent {
            AwaistagApp()
        }
    }
}

@Composable
fun AwaistagApp() {

    val products = listOf(
        Product("Smart Watch", 2500, "Electronics", "Smart digital watch"),
        Product("Wireless Headphones", 1800, "Electronics", "Wireless sound"),
        Product("Ladies Handbag", 2000, "Fashion", "Stylish handbag"),
        Product("Sports Shoes", 3200, "Fashion", "Comfortable shoes"),
        Product("Home Decor", 1500, "Home", "Beautiful home decor"),
        Product("Beauty Kit", 1200, "Beauty", "Beauty products")
    )

    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var cart by remember { mutableStateOf(mapOf<String, Int>()) }
    var showCart by remember { mutableStateOf(false) }

    val categories = listOf("All", "Electronics", "Fashion", "Home", "Beauty")

    val filteredProducts = products.filter {
        (selectedCategory == "All" || it.category == selectedCategory) &&
        it.name.contains(search, ignoreCase = true)
    }

    val cartProducts = products.filter {
        (cart[it.name] ?: 0) > 0
    }

    val total = cartProducts.sumOf {
        it.price * (cart[it.name] ?: 0)
    }

    val cartCount = cart.values.sum()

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
                Text(
                    "AWAISTAG",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )

                Button(onClick = {
                    showCart = !showCart
                }) {
                    Text(if (showCart) "Back" else "Cart ($cartCount)")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (showCart) {

                Text(
                    "My Shopping Cart",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (cartProducts.isEmpty()) {
                    Text("Your cart is empty.")
                } else {

                    LazyColumn(
                        modifier = Modifier.weight(1f)
                    ) {
                        items(cartProducts) { product ->

                            val quantity = cart[product.name] ?: 0

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Text(
                                        product.name,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Text("Price: Rs. ${product.price}")
                                    Text("Quantity: $quantity")

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(onClick = {
                                            cart = if (quantity <= 1) {
                                                cart - product.name
                                            } else {
                                                cart + (product.name to quantity - 1)
                                            }
                                        }) {
                                            Text("-")
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        Button(onClick = {
                                            cart = cart + (product.name to quantity + 1)
                                        }) {
                                            Text("+")
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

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

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        "Total Bill: Rs. $total",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

            } else {

                Text(
                    "Welcome to Awaistag!",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Search products") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text("Categories", fontWeight = FontWeight.Bold)

                Row(
                    modifier = Modifier.fillMaxWidth()
                ) {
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

                LazyColumn(
                    modifier = Modifier.weight(1f)
                ) {
                    items(filteredProducts) { product ->

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Text(
                                    product.name,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Text(product.category)
                                Text(product.description)

                                Text(
                                    "Rs. ${product.price}",
                                    fontWeight = FontWeight.Bold
                                )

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
