import Foundation

struct Topic: Equatable {
    let category: String
    let word: String
}

/** The secret words, by category (a port of the Android `game/Topics.kt`). Every non-imposter sees the category and the word. */
enum Topics {
    /** Categories in a fixed order, with their words. */
    static let categories: [(name: String, words: [String])] = [
        ("Place", [
            "Beach", "Airport", "Hospital", "School", "Library",
            "Cinema", "Museum", "Zoo", "Supermarket", "Gym",
            "Prison", "Casino", "Castle", "Desert island", "Space station",
            "Submarine", "Farm", "Circus", "Hotel", "Restaurant",
            "Train station", "Church", "Ski resort", "Campsite", "Police station",
            "Bank", "Theme park", "Football stadium", "Swimming pool", "Nightclub",
        ]),
        ("Food", [
            "Pizza", "Sushi", "Pancakes", "Spaghetti", "Burger",
            "Tacos", "Curry", "Ice cream", "Chocolate cake", "Porridge",
            "Fish and chips", "Popcorn", "Lasagne", "Toast", "Omelette",
            "Doughnut", "Banana", "Strawberry", "Cheese", "Soup",
            "Salad", "Hot dog", "Kebab", "Roast chicken", "Burrito",
            "Croissant", "Apple pie", "Noodles", "Steak", "Nachos",
        ]),
        ("Animal", [
            "Lion", "Elephant", "Penguin", "Giraffe", "Shark",
            "Dolphin", "Kangaroo", "Owl", "Snake", "Horse",
            "Cow", "Pig", "Monkey", "Tiger", "Panda",
            "Koala", "Crocodile", "Eagle", "Octopus", "Bear",
            "Wolf", "Fox", "Rabbit", "Hedgehog", "Camel",
            "Zebra", "Parrot", "Frog", "Spider", "Bee",
        ]),
        ("Famous person", [
            "Albert Einstein", "Cleopatra", "William Shakespeare", "Napoleon", "Leonardo da Vinci",
            "Mozart", "Abraham Lincoln", "Marie Curie", "Isaac Newton", "Julius Caesar",
            "Charles Darwin", "Queen Victoria", "Christopher Columbus", "Neil Armstrong", "Mahatma Gandhi",
            "Martin Luther King Jr.", "Elvis Presley", "Marilyn Monroe", "Charlie Chaplin", "Vincent van Gogh",
            "Pablo Picasso", "Beethoven", "Henry VIII", "Genghis Khan", "Florence Nightingale",
            "Amelia Earhart", "Thomas Edison", "Galileo", "Muhammad Ali", "Joan of Arc",
        ]),
        ("Job", [
            "Doctor", "Teacher", "Firefighter", "Chef", "Pilot",
            "Astronaut", "Police officer", "Farmer", "Dentist", "Plumber",
            "Lawyer", "Hairdresser", "Builder", "Nurse", "Vet",
            "Taxi driver", "Footballer", "Actor", "Singer", "Scientist",
            "Magician", "Lifeguard", "Postman", "Waiter", "Judge",
            "Soldier", "Mechanic", "Librarian", "Photographer", "Zookeeper",
        ]),
        ("Sport", [
            "Football", "Tennis", "Golf", "Basketball", "Boxing",
            "Swimming", "Rugby", "Cricket", "Ice hockey", "Skiing",
            "Surfing", "Cycling", "Darts", "Snooker", "Baseball",
            "Volleyball", "Table tennis", "Wrestling", "Gymnastics", "Horse racing",
            "Formula 1", "Badminton", "Skateboarding", "Archery", "Fencing",
            "Marathon", "Bowling", "Rowing", "Sumo", "Powerlifting",
        ]),
        ("Object", [
            "Umbrella", "Toothbrush", "Mirror", "Ladder", "Candle",
            "Pillow", "Guitar", "Clock", "Scissors", "Bicycle",
            "Camera", "Telescope", "Hammer", "Kettle", "Sunglasses",
            "Backpack", "Balloon", "Key", "Wallet", "Remote control",
            "Microwave", "Lamp", "Piano", "Suitcase", "Tent",
            "Treasure chest", "Crown", "Rubber duck", "Fridge", "Vacuum cleaner",
        ]),
        ("Fictional character", [
            "Santa Claus", "Sherlock Holmes", "Robin Hood", "Dracula", "Frankenstein's monster",
            "Cinderella", "King Arthur", "Peter Pan", "Tooth Fairy", "Easter Bunny",
            "Pinocchio", "Alice in Wonderland", "Snow White", "Little Red Riding Hood", "Zeus",
            "Hercules", "Merlin", "Captain Hook", "The Big Bad Wolf", "Rapunzel",
            "Aladdin", "Tarzan", "Robinson Crusoe", "Genie", "Mermaid",
            "Unicorn", "Dragon", "Zombie", "Vampire", "Werewolf",
        ]),
        ("Country", [
            "France", "Japan", "Brazil", "Egypt", "Australia",
            "Canada", "Italy", "Mexico", "India", "China",
            "Ireland", "Spain", "Germany", "Greece", "Russia",
            "USA", "Iceland", "Jamaica", "Kenya", "Norway",
            "Peru", "Thailand", "New Zealand", "Switzerland", "Scotland",
            "Argentina", "Netherlands", "Portugal", "Turkey", "South Africa",
        ]),
    ]

    static func words(in category: String) -> [String] {
        categories.first { $0.name == category }?.words ?? []
    }

    static func random(_ random: Rand) -> Topic {
        let category = random.pick(categories)
        return Topic(category: category.name, word: random.pick(category.words))
    }
}
