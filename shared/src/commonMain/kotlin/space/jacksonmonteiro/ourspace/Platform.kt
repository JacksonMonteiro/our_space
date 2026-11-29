package space.jacksonmonteiro.ourspace

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform