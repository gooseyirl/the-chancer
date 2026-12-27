package com.gooseco.thechancer.game

import kotlin.random.Random

data class Topic(val category: String, val word: String)

/** The secret words, by category. Every non-imposter sees the category and the word. */
object Topics {
    val categories: Map<String, List<String>> = linkedMapOf(
        "Place" to listOf(
            "Beach", "Airport", "Hospital", "School", "Library",
            "Cinema", "Museum", "Zoo", "Supermarket", "Gym",
            "Prison", "Casino", "Castle", "Desert island", "Space station",
            "Submarine", "Farm", "Circus", "Hotel", "Restaurant",
            "Train station", "Church", "Ski resort", "Campsite", "Police station",
            "Bank", "Theme park", "Football stadium", "Swimming pool", "Nightclub",
        ),
        "Food" to listOf(
            "Pizza", "Sushi", "Pancakes", "Spaghetti", "Burger",
            "Tacos", "Curry", "Ice cream", "Chocolate cake", "Porridge",
            "Fish and chips", "Popcorn", "Lasagne", "Toast", "Omelette",
            "Doughnut", "Banana", "Strawberry", "Cheese", "Soup",
            "Salad", "Hot dog", "Kebab", "Roast chicken", "Burrito",
            "Croissant", "Apple pie", "Noodles", "Steak", "Nachos",
        ),
        "Animal" to listOf(
            "Lion", "Elephant", "Penguin", "Giraffe", "Shark",
            "Dolphin", "Kangaroo", "Owl", "Snake", "Horse",
            "Cow", "Pig", "Monkey", "Tiger", "Panda",
            "Koala", "Crocodile", "Eagle", "Octopus", "Bear",
            "Wolf", "Fox", "Rabbit", "Hedgehog", "Camel",
            "Zebra", "Parrot", "Frog", "Spider", "Bee",
        ),
        "Famous person" to listOf(
            "Albert Einstein", "Cleopatra", "William Shakespeare", "Napoleon", "Leonardo da Vinci",
            "Mozart", "Abraham Lincoln", "Marie Curie", "Isaac Newton", "Julius Caesar",
            "Charles Darwin", "Queen Victoria", "Christopher Columbus", "Neil Armstrong", "Mahatma Gandhi",
            "Martin Luther King Jr.", "Elvis Presley", "Marilyn Monroe", "Charlie Chaplin", "Vincent van Gogh",
            "Pablo Picasso", "Beethoven", "Henry VIII", "Genghis Khan", "Florence Nightingale",
            "Amelia Earhart", "Thomas Edison", "Galileo", "Muhammad Ali", "Joan of Arc",
        ),
        "Job" to listOf(
            "Doctor", "Teacher", "Firefighter", "Chef", "Pilot",
            "Astronaut", "Police officer", "Farmer", "Dentist", "Plumber",
            "Lawyer", "Hairdresser", "Builder", "Nurse", "Vet",
            "Taxi driver", "Footballer", "Actor", "Singer", "Scientist",
            "Magician", "Lifeguard", "Postman", "Waiter", "Judge",
            "Soldier", "Mechanic", "Librarian", "Photographer", "Zookeeper",
        ),
        "Sport" to listOf(
            "Football", "Tennis", "Golf", "Basketball", "Boxing",
            "Swimming", "Rugby", "Cricket", "Ice hockey", "Skiing",
            "Surfing", "Cycling", "Darts", "Snooker", "Baseball",
            "Volleyball", "Table tennis", "Wrestling", "Gymnastics", "Horse racing",
            "Formula 1", "Badminton", "Skateboarding", "Archery", "Fencing",
            "Marathon", "Bowling", "Rowing", "Sumo", "Powerlifting",
        ),
        "Object" to listOf(
            "Umbrella", "Toothbrush", "Mirror", "Ladder", "Candle",
            "Pillow", "Guitar", "Clock", "Scissors", "Bicycle",
            "Camera", "Telescope", "Hammer", "Kettle", "Sunglasses",
            "Backpack", "Balloon", "Key", "Wallet", "Remote control",
            "Microwave", "Lamp", "Piano", "Suitcase", "Tent",
            "Treasure chest", "Crown", "Rubber duck", "Fridge", "Vacuum cleaner",
        ),
        "Fictional character" to listOf(
            "Santa Claus", "Sherlock Holmes", "Robin Hood", "Dracula", "Frankenstein's monster",
            "Cinderella", "King Arthur", "Peter Pan", "Tooth Fairy", "Easter Bunny",
            "Pinocchio", "Alice in Wonderland", "Snow White", "Little Red Riding Hood", "Zeus",
            "Hercules", "Merlin", "Captain Hook", "The Big Bad Wolf", "Rapunzel",
            "Aladdin", "Tarzan", "Robinson Crusoe", "Genie", "Mermaid",
            "Unicorn", "Dragon", "Zombie", "Vampire", "Werewolf",
        ),
        "Country" to listOf(
            "France", "Japan", "Brazil", "Egypt", "Australia",
            "Canada", "Italy", "Mexico", "India", "China",
            "Ireland", "Spain", "Germany", "Greece", "Russia",
            "USA", "Iceland", "Jamaica", "Kenya", "Norway",
            "Peru", "Thailand", "New Zealand", "Switzerland", "Scotland",
            "Argentina", "Netherlands", "Portugal", "Turkey", "South Africa",
        ),
    )

    fun random(random: Random = Random.Default): Topic {
        val category = categories.keys.random(random)
        return Topic(category, categories.getValue(category).random(random))
    }
}
