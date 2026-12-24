
package com.awaistag.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class Product(
    val name: String,
    val price: String,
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
        Product("Smart Watch", "Rs. 2,500", "Electronics", "Modern smart watch"),
        Product("Wireless Headphones", "Rs. 1,800", "Electronics", "Wireless audio"),
        Product("Ladies Handbag", "Rs. 2,000", "Fashion", "Stylish handbag"),
        Product("Sports Shoes", "Rs. 3,200", "Fashion", "Comfortable sports shoes"),
        Product("Home Decor", "Rs. 1,500", "Home", "Beautiful home decoration"),
        Product("Beauty Kit", "Rs. 1,200", "Beauty", "Beauty essentials")
    )

    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var cartCount by remember { mutableIntStateOf(0) }

    val categories = listOf(
        "All", "Electronics", "Fashion", "Home", "Beauty"
    )

    val filteredProducts = products.filter {
        (selectedCategory == "All" ||
            it.category == selectedCategory) &&
            it.name.contains(search, ignoreCase = true)
    }

    MaterialTheme {
        Scaffold(
            containerColor = Color(0xFFF5F6FA)
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "AWAISTAG",
                                fontSize = 27.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF1769AA)
                            )
                            Text(
                                "Your Online Shopping Store",
                                color = Color.DarkGray,
                                fontSize = 13.sp
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1769AA)
                        ) {
                            Text(
                                "Cart: $cartCount",
                                color = Color.White,
                                modifier = Modifier.padding(12.dp),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                item {
                    Surface(
                        color = Color(0xFF1769AA),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Text(
                                "Welcome to Awaistag!",
                                color = Color.White,
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Discover products you love.",
                                color = Color.White
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search products...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                }

                item {
                    Text(
                        "Shop by Category",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(categories) { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = {
                                    selectedCategory = category
                                },
                                label = { Text(category) }
                            )
                        }
                    }
                }

                item {
                    Text(
                        "Popular Products",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(filteredProducts) { product ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White
                        ),
                        elevation = CardDefaults.cardElevation(2.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                product.name,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                product.category,
                                color = Color.Gray,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(product.description)
                            Spacer(Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    product.price,
                                    color = Color(0xFF1769AA),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )

                                Button(
                                    onClick = { cartCount++ }
                                ) {
                                    Text("Add to Cart")
                                }
                            }
                        }
                    }
                }

                if (filteredProducts.isEmpty()) {
                    item {
                        Text("No products found.")
                    }
                }

                item {
                    Text(
                        "AWAISTAG • Happy Shopping!",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        color = Color.Gray,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
