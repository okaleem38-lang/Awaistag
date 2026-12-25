
package com.awaistag.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DeepGreen = Color(0xFF126B3A)
private val FreshGreen = Color(0xFF269B58)
private val LightGreen = Color(0xFFEAF5ED)
private val White = Color.White

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AwaistagApp()
        }
    }
}

data class Category(
    val name: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@Composable
fun AwaistagApp() {
    val categories = listOf(
        Category("Tech & Gadgets", Icons.Default.PhoneAndroid),
        Category("Fashion Studio", Icons.Default.Checkroom),
        Category("Home & Decor", Icons.Default.Home),
        Category("Beauty & Care", Icons.Default.Face),
        Category("Daily Essentials", Icons.Default.ShoppingBasket),
        Category("Sports & Fitness", Icons.Default.FitnessCenter),
        Category("Toys & Games", Icons.Default.Toys),
        Category("Books & Stationery", Icons.Default.MenuBook),
        Category("Auto Accessories", Icons.Default.DirectionsCar),
        Category("Kids & Baby", Icons.Default.ChildCare)
    )

    var selectedTab by remember { mutableStateOf("Home") }
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("") }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = DeepGreen,
            secondary = FreshGreen,
            background = Color(0xFFF7FAF7),
            surface = White
        )
    ) {
        Scaffold(
            containerColor = Color(0xFFF7FAF7),
            bottomBar = {
                NavigationBar(containerColor = White) {
                    val tabs = listOf(
                        "Home" to Icons.Default.Home,
                        "Categories" to Icons.Default.Category,
                        "Cart" to Icons.Default.ShoppingCart,
                        "Orders" to Icons.Default.Receipt,
                        "Account" to Icons.Default.Person
                    )

                    tabs.forEach { (name, icon) ->
                        NavigationBarItem(
                            selected = selectedTab == name,
                            onClick = { selectedTab = name },
                            icon = { Icon(icon, contentDescription = name) },
                            label = { Text(name) }
                        )
                    }
                }
            }
        ) { padding ->

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DeepGreen)
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "Awaistag",
                            fontSize = 27.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = White
                        )
                        Text(
                            "Your Style. Your Choice.",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }

                    Icon(
                        Icons.Default.ShoppingBag,
                        contentDescription = "Shopping",
                        tint = White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    placeholder = { Text("Search Awaistag products...") },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null)
                    },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true
                )

                when (selectedTab) {
                    "Home", "Categories" -> {
                        Row(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(165.dp)
                                    .fillMaxHeight()
                                    .background(White)
                            ) {
                                Text(
                                    "CATEGORIES",
                                    modifier = Modifier.padding(12.dp),
                                    color = DeepGreen,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )

                                LazyColumn {
                                    items(categories) { category ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    selectedCategory = category.name
                                                    selectedTab = "Categories"
                                                }
                                                .background(
                                                    if (selectedCategory == category.name)
                                                        LightGreen
                                                    else White
                                                )
                                                .padding(
                                                    horizontal = 10.dp,
                                                    vertical = 13.dp
                                                )
                                        ) {
                                            Icon(
                                                category.icon,
                                                contentDescription = null,
                                                tint = DeepGreen,
                                                modifier = Modifier.size(23.dp)
                                            )
                                            Spacer(Modifier.height(5.dp))
                                            Text(
                                                category.name,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = DeepGreen
                                            )
                                        }
                                        HorizontalDivider(
                                            color = LightGreen
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp)
                            ) {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = DeepGreen
                                    ),
                                    shape = RoundedCornerShape(18.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp)
                                    ) {
                                        Text(
                                            "WELCOME TO AWAISTAG",
                                            color = White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            "Discover Your\nFavourite Things",
                                            color = White,
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            "A fresh shopping experience.",
                                            color = White
                                        )
                                    }
                                }

                                Spacer(Modifier.height(20.dp))

                                Text(
                                    if (selectedCategory.isBlank())
                                        "Recommended For You"
                                    else selectedCategory,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DeepGreen
                                )

                                Spacer(Modifier.height(10.dp))

                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = White
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            Icons.Default.Storefront,
                                            contentDescription = null,
                                            tint = FreshGreen,
                                            modifier = Modifier.size(42.dp)
                                        )
                                        Text(
                                            "Products Coming Soon",
                                            color = DeepGreen,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "Owner will add products here.",
                                            color = Color.Gray,
                                            fontSize = 12.sp
                                        )
                                    }
                                }

                                Spacer(Modifier.height(20.dp))

                                Text(
                                    "Trending Products",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DeepGreen
                                )
                            }
                        }
                    }

                    else -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "$selectedTab Coming Soon",
                                color = DeepGreen,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
