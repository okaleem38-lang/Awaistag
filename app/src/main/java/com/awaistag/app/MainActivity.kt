package com.awaistag.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api     
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

data class Product(
    val name: String,
    val price: String,
    val category: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AwaistagApp()
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AwaistagApp() {
    val products = listOf(
        Product("Smart Watch", "Rs. 2,500", "Electronics"),
        Product("Wireless Headphones", "Rs. 1,800", "Electronics"),
        Product("Ladies Handbag", "Rs. 2,000", "Fashion"),
        Product("Sports Shoes", "Rs. 3,200", "Fashion")
    )

    var search by remember { mutableStateOf("") }
    var cartCount by remember { mutableIntStateOf(0) }

    MaterialTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("AWAISTAG") }
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
            ) {
                item {
                    Text(
                        "Welcome to Awaistag!",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text("Your online marketplace")
                    Spacer(Modifier.height(16.dp))

                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text("Search products") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Cart: $cartCount items")
                    Spacer(Modifier.height(16.dp))
                    Text("Popular Products")
                }

                items(products.filter {
                    it.name.contains(search, ignoreCase = true)
                }) { product ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(product.name)
                            Text(product.category)
                            Text(product.price)
                            Button(onClick = {
                                cartCount++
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
