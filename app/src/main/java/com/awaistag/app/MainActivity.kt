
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
    val id: Int,
    val name: String,
    val price: Int,
    val category: String,
    val seller: String
)

@Composable
fun AwaistagApp() {
    var products by remember {
        mutableStateOf(
            listOf(
                Product(1, "Smart Watch", 2500, "Electronics", "Admin"),
                Product(2, "Wireless Headphones", 1800, "Electronics", "Admin"),
                Product(3, "Ladies Handbag", 2000, "Fashion", "Admin"),
                Product(4, "Sports Shoes", 3200, "Fashion", "Admin"),
                Product(5, "Home Decor", 1500, "Home", "Admin"),
                Product(6, "Beauty Kit", 1200, "Beauty", "Admin")
            )
        )
    }

    var isLoggedIn by remember { mutableStateOf(false) }
    var userName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("Customer") }

    var search by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var newPrice by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf("Electronics") }
    var selectedPage by remember { mutableStateOf("Home") }
    var message by remember { mutableStateOf("") }

    var cart by remember { mutableStateOf(mapOf<Int, Int>()) }

    val totalProducts = products.size
    val totalCartItems = cart.values.sum()
    val cartTotal = products.sumOf {
        it.price * (cart[it.id] ?: 0)
    }

    val filteredProducts = products.filter {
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

                Text("Account Login", fontSize = 22.sp)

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

                Text("Select Account Type")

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
                        if (userName.isBlank() || email.isBlank() ||
                            password.length < 6
                        ) {
                            message = "Please fill all fields."
                        } else if (role == "Admin") {
                            message = "Admin demo access is not enabled."
                        } else {
                            isLoggedIn = true
                            selectedPage = "Home"
                            message = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Login")
                }

                Text(message)

            } else {
                Text(
                    "AWAISTAG",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )

                Text("Welcome, $userName ($role)")

                if (role == "Admin") {
                    Row {
                        TextButton(onClick = {
                            selectedPage = "Dashboard"
                        }) {
                            Text("Dashboard")
                        }

                        TextButton(onClick = {
                            selectedPage = "Products"
                        }) {
                            Text("Products")
                        }
                    }

                    when (selectedPage) {
                        "Dashboard" -> {
                            Text(
                                "Admin Dashboard",
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Card(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("Total Products")
                                    Text("$totalProducts", fontSize = 25.sp)
                                }
                            }

                            Card(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("Cart Items")
                                    Text("$totalCartItems", fontSize = 25.sp)
                                }
                            }

                            Card(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("Cart Value")
                                    Text("Rs. $cartTotal", fontSize = 25.sp)
                                }
                            }
                        }

                        "Products" -> {
                            Text(
                                "Manage Products",
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold
                            )

                            OutlinedTextField(
                                value = newName,
                                onValueChange = { newName = it },
                                label = { Text("Product Name") },
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = newPrice,
                                onValueChange = { newPrice = it },
                                label = { Text("Price") },
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = newCategory,
                                onValueChange = { newCategory = it },
                                label = { Text("Category") },
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(onClick = {
                                val price = newPrice.toIntOrNull()

                                if (newName.isBlank() || price == null || price <= 0) {
                                    message = "Enter valid product details."
                                } else {
                                    val nextId = (products.maxOfOrNull { it.id } ?: 0) + 1
                                    products = products + Product(
                                        nextId,
                                        newName,
                                        price,
                                        newCategory,
                                        "Admin"
                                    )
                                    newName = ""
                                    newPrice = ""
                                    message = "Product added."
                                }
                            }) {
                                Text("Add Product")
                            }

                            Text(message)

                            LazyColumn {
                                items(products) { product ->
                                    Card(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 5.dp)
                                    ) {
                                        Column(Modifier.padding(12.dp)) {
                                            Text(product.name, fontWeight = FontWeight.Bold)
                                            Text("Rs. ${product.price}")
                                            Text(product.category)
                                            Text("Seller: ${product.seller}")

                                            TextButton(onClick = {
                                                products = products.filter {
                                                    it.id != product.id
                                                }
                                                cart = cart - product.id
                                            }) {
                                                Text("Delete Product")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            Text("Select an admin section.")
                        }
                    }

                } else {
                    Text(
                        "Product Store",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text("Search Products") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(filteredProducts) { product ->
                            Card(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp)
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(product.name, fontWeight = FontWeight.Bold)
                                    Text(product.category)
                                    Text("Rs. ${product.price}")

                                    Button(onClick = {
                                        val quantity = cart[product.id] ?: 0
                                        cart = cart + (product.id to quantity + 1)
                                    }) {
                                        Text("Add to Cart")
                                    }
                                }
                            }
                        }
                    }

                    Text("Cart Items: $totalCartItems")
                    Text("Cart Total: Rs. $cartTotal")
                }

                TextButton(onClick = {
                    isLoggedIn = false
                    password = ""
                    message = ""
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
