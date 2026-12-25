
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth

private val DeepGreen = Color(0xFF126B3A)
private val FreshGreen = Color(0xFF269B58)
private val LightGreen = Color(0xFFEAF5ED)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AwaistagApp()
        }
    }
}

data class ShopCategory(
    val name: String,
    val icon: ImageVector
)

@Composable
fun AwaistagApp() {
    var page by remember { mutableStateOf("welcome") }
    var selectedCategory by remember { mutableStateOf("") }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = DeepGreen,
            secondary = FreshGreen,
            background = Color(0xFFF7FAF7)
        )
    ) {
        when (page) {
            "welcome" -> WelcomeScreen(
                onSignup = { page = "signup" },
                onLogin = { page = "login" },
                onGuest = { page = "home" }
            )

            "signup" -> AccountScreen(
                title = "Create Your Account",
                buttonText = "Sign Up",
                onBack = { page = "welcome" },
                onSuccess = { page = "home" }
            )

            "login" -> AccountScreen(
                title = "Welcome Back",
                buttonText = "Login",
                onBack = { page = "welcome" },
                onSuccess = { page = "home" }
            )

            else -> ShoppingHome(
                selectedCategory = selectedCategory,
                onCategorySelected = {
                    selectedCategory = it
                },
                onLogout = {
                    FirebaseAuth.getInstance().signOut()
                    page = "welcome"
                }
            )
        }
    }
}

@Composable
fun WelcomeScreen(
    onSignup: () -> Unit,
    onLogin: () -> Unit,
    onGuest: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.ShoppingBag,
            contentDescription = null,
            tint = FreshGreen,
            modifier = Modifier.size(76.dp)
        )

        Spacer(Modifier.height(12.dp))

        Text(
            "Awaistag",
            fontSize = 38.sp,
            fontWeight = FontWeight.ExtraBold,
            color = DeepGreen
        )

        Text(
            "Your Style. Your Choice.",
            color = FreshGreen,
            fontSize = 15.sp
        )

        Spacer(Modifier.height(35.dp))

        Text(
            "Welcome to Awaistag",
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold,
            color = DeepGreen
        )

        Text(
            "Discover products you love.",
            color = Color.Gray
        )

        Spacer(Modifier.height(30.dp))

        Button(
            onClick = onSignup,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Sign Up")
        }

        Spacer(Modifier.height(10.dp))

        OutlinedButton(
            onClick = onLogin,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Login")
        }

        Spacer(Modifier.height(16.dp))

        TextButton(onClick = onGuest) {
            Text(
                "Continue as Guest",
                color = DeepGreen,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(30.dp))

        Text(
            "A better way to shop.",
            color = Color.Gray,
            fontSize = 12.sp
        )
    }
}

@Composable
fun AccountScreen(
    title: String,
    buttonText: String,
    onBack: () -> Unit,
    onSuccess: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    val auth = remember { FirebaseAuth.getInstance() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            title,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = DeepGreen
        )

        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email Address") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email
            )
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation()
        )

        Spacer(Modifier.height(18.dp))

        Button(
            onClick = {
                if (email.isBlank() || password.length < 6) {
                    message = "Valid email aur kam az kam 6 characters ka password enter karein."
                } else {
                    loading = true
                    message = ""

                    val task = if (buttonText == "Sign Up") {
                        auth.createUserWithEmailAndPassword(
                            email.trim(),
                            password
                        )
                    } else {
                        auth.signInWithEmailAndPassword(
                            email.trim(),
                            password
                        )
                    }

                    task.addOnCompleteListener { result ->
                        loading = false

                        if (result.isSuccessful) {
                            onSuccess()
                        } else {
                            message = result.exception?.localizedMessage
                                ?: "Account request failed."
                        }
                    }
                }
            },
            enabled = !loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (loading) "Please wait..." else buttonText)
        }

        Spacer(Modifier.height(12.dp))
        Text(message, color = Color.Red)

        TextButton(onClick = onBack) {
            Text("Back", color = DeepGreen)
        }
    }
}

@Composable
fun ShoppingHome(
    selectedCategory: String,
    onCategorySelected: (String) -> Unit,
    onLogout: () -> Unit
) {
    val categories = listOf(
        ShopCategory("Tech & Gadgets", Icons.Default.PhoneAndroid),
        ShopCategory("Fashion Studio", Icons.Default.Checkroom),
        ShopCategory("Home & Decor", Icons.Default.Home),
        ShopCategory("Beauty & Care", Icons.Default.Face),
        ShopCategory("Daily Essentials", Icons.Default.ShoppingBasket),
        ShopCategory("Sports & Fitness", Icons.Default.FitnessCenter),
        ShopCategory("Toys & Games", Icons.Default.Toys),
        ShopCategory("Books & Stationery", Icons.Default.MenuBook),
        ShopCategory("Auto Accessories", Icons.Default.DirectionsCar),
        ShopCategory("Kids & Baby", Icons.Default.ChildCare)
    )

    var search by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf("Home") }

    Scaffold(
        containerColor = Color(0xFFF7FAF7),
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                val tabs = listOf(
                    "Home" to Icons.Default.Home,
                    "Categories" to Icons.Default.Category,
                    "Cart" to Icons.Default.ShoppingCart,
                    "Orders" to Icons.Default.Receipt,
                    "Account" to Icons.Default.Person
                )

                tabs.forEach { (name, icon) ->
                    NavigationBarItem(
                        selected = tab == name,
                        onClick = {
                            tab = name
                        },
                        icon = {
                            Icon(icon, contentDescription = name)
                        },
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
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Awaistag",
                        fontSize = 27.sp,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "Your Style. Your Choice.",
                        color = Color.White
                    )
                }

                Icon(
                    Icons.Default.ShoppingBag,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                placeholder = { Text("Search products...") },
                leadingIcon = {
                    Icon(Icons.Default.Search, null)
                },
                shape = RoundedCornerShape(14.dp),
                singleLine = true
            )

            if (tab == "Account") {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        "My Account",
                        color = DeepGreen,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onLogout) {
                        Text("Logout")
                    }
                }
            } else if (tab == "Cart" || tab == "Orders") {
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "$tab Coming Soon",
                        color = DeepGreen,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Row(Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .width(155.dp)
                            .fillMaxHeight()
                            .background(Color.White)
                    ) {
                        Text(
                            "CATEGORIES",
                            color = DeepGreen,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(12.dp)
                        )

                        LazyColumn {
                            items(categories) { category ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onCategorySelected(category.name)
                                            tab = "Categories"
                                        }
                                        .background(
                                            if (selectedCategory == category.name)
                                                LightGreen
                                            else Color.White
                                        )
                                        .padding(12.dp)
                                ) {
                                    Icon(
                                        category.icon,
                                        contentDescription = null,
                                        tint = DeepGreen
                                    )
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        category.name,
                                        color = DeepGreen,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                HorizontalDivider(color = LightGreen)
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = DeepGreen
                            ),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    "WELCOME TO AWAISTAG",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Discover Your Favourite Things",
                                    color = Color.White,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    "Explore our collections.",
                                    color = Color.White
                                )
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        Text(
                            if (selectedCategory.isBlank())
                                "Recommended For You"
                            else selectedCategory,
                            color = DeepGreen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )

                        Spacer(Modifier.height(12.dp))

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White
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
                                    modifier = Modifier.size(38.dp)
                                )
                                Text(
                                    "Products Coming Soon",
                                    color = DeepGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        Text(
                            "Trending Products",
                            color = DeepGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
