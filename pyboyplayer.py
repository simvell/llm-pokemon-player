import threading
import io
import base64
from PIL import Image
from flask import Flask, send_file, request, jsonify
from pyboy import PyBoy
from pyboy.utils import WindowEvent

# Initialize PyBoy
pyboy = PyBoy("../../Gameboy/Pokemon Red Full Color.gb", window="SDL2", sound_volume=0)

# Create a dictionary to map button names to WindowEvent press/release.
BUTTON_MAP_PRESS = {
    "up": WindowEvent.PRESS_ARROW_UP,
    "down": WindowEvent.PRESS_ARROW_DOWN,
    "left": WindowEvent.PRESS_ARROW_LEFT,
    "right": WindowEvent.PRESS_ARROW_RIGHT,
    "a": WindowEvent.PRESS_BUTTON_A,
    "b": WindowEvent.PRESS_BUTTON_B,
    "start": WindowEvent.PRESS_BUTTON_START,
    "select": WindowEvent.PRESS_BUTTON_SELECT,
}

BUTTON_MAP_RELEASE = {
    "up": WindowEvent.RELEASE_ARROW_UP,
    "down": WindowEvent.RELEASE_ARROW_DOWN,
    "left": WindowEvent.RELEASE_ARROW_LEFT,
    "right": WindowEvent.RELEASE_ARROW_RIGHT,
    "a": WindowEvent.RELEASE_BUTTON_A,
    "b": WindowEvent.RELEASE_BUTTON_B,
    "start": WindowEvent.RELEASE_BUTTON_START,
    "select": WindowEvent.RELEASE_BUTTON_SELECT,
}

POKEMON_RAW = """
01	001	Rhydon	Rhydon	Ground	Rock
02	002	Kangaskhan	Kangaskhan	Normal
03	003	Nidoran♂	Nidoran♂	Poison
04	004	Clefairy	Clefairy	Normal
05	005	Spearow	Spearow	Normal	Flying
06	006	Voltorb	Voltorb	Electric
07	007	Nidoking	Nidoking	Poison	Ground
08	008	Slowbro	Slowbro	Water	Psychic
09	009	Ivysaur	Ivysaur	Grass	Poison
0A	010	Exeggutor	Exeggutor	Grass	Psychic
0B	011	Lickitung	Lickitung	Normal
0C	012	Exeggcute	Exeggcute	Grass	Psychic
0D	013	Grimer	Grimer	Poison
0E	014	Gengar	Gengar	Ghost	Poison
0F	015	Nidoran♀	Nidoran♀	Poison
10	016	Nidoqueen	Nidoqueen	Poison	Ground
11	017	Cubone	Cubone	Ground
12	018	Rhyhorn	Rhyhorn	Ground	Rock
13	019	Lapras	Lapras	Water	Ice
14	020	Arcanine	Arcanine	Fire
15	021	Mew	Mew	Psychic
16	022	Gyarados	Gyarados	Water	Flying
17	023	Shellder	Shellder	Water
18	024	Tentacool	Tentacool	Water	Poison
19	025	Gastly	Gastly	Ghost	Poison
1A	026	Scyther	Scyther	Bug	Flying
1B	027	Staryu	Staryu	Water
1C	028	Blastoise	Blastoise	Water
1D	029	Pinsir	Pinsir	Bug
1E	030	Tangela	Tangela	Grass
1F	031	MissingNo.	MissingNo. (Scizor)	Bird	Normal
20	032	MissingNo.	MissingNo. (Shuckle)	Bird	Normal
21	033	Growlithe	Growlithe	Fire
22	034	Onix	Onix	Rock	Ground
23	035	Fearow	Fearow	Normal	Flying
24	036	Pidgey	Pidgey	Normal	Flying
25	037	Slowpoke	Slowpoke	Water	Psychic
26	038	Kadabra	Kadabra	Psychic
27	039	Graveler	Graveler	Rock	Ground
28	040	Chansey	Chansey	Normal
29	041	Machoke	Machoke	Fighting
2A	042	Mr. Mime	Mr. Mime	Psychic
2B	043	Hitmonlee	Hitmonlee	Fighting
2C	044	Hitmonchan	Hitmonchan	Fighting
2D	045	Arbok	Arbok	Poison
2E	046	Parasect	Parasect	Bug	Grass
2F	047	Psyduck	Psyduck	Water
30	048	Drowzee	Drowzee	Psychic
31	049	Golem	Golem	Rock	Ground
32	050	MissingNo.	MissingNo. (Heracross)	Bird	Normal
33	051	Magmar	Magmar	Fire
34	052	MissingNo.	MissingNo. (Ho-Oh)	Bird	Normal
35	053	Electabuzz	Electabuzz	Electric
36	054	Magneton	Magneton	Electric
37	055	Koffing	Koffing	Poison
38	056	MissingNo.	MissingNo. (Sneasel)	Bird	Normal
39	057	Mankey	Mankey	Fighting
3A	058	Seel	Seel	Water
3B	059	Diglett	Diglett	Ground
3C	060	Tauros	Tauros	Normal
3D	061	MissingNo.	MissingNo. (Teddiursa)	Bird	Normal
3E	062	MissingNo.	MissingNo. (Ursaring)	Bird	Normal
3F	063	MissingNo.	MissingNo. (Slugma)	Bird	Normal
40	064	Farfetch'd	Farfetch'd	Normal	Flying
41	065	Venonat	Venonat	Bug	Poison
42	066	Dragonite	Dragonite	Dragon	Flying
43	067	MissingNo.	MissingNo. (Magcargo)	Bird	Normal
44	068	MissingNo.	MissingNo. (Swinub)	Bird	Normal
45	069	MissingNo.	MissingNo. (Piloswine)	Bird	Normal
46	070	Doduo	Doduo	Normal	Flying
47	071	Poliwag	Poliwag	Water
48	072	Jynx	Jynx	Ice	Psychic
49	073	Moltres	Moltres	Fire	Flying
4A	074	Articuno	Articuno	Ice	Flying
4B	075	Zapdos	Zapdos	Electric	Flying
4C	076	Ditto	Ditto	Normal
4D	077	Meowth	Meowth	Normal
4E	078	Krabby	Krabby	Water
4F	079	MissingNo.	MissingNo. (Corsola)	Bird	Normal
50	080	MissingNo.	MissingNo. (Remoraid)	Bird	Normal
51	081	MissingNo.	MissingNo. (Octillery)	Bird	Normal
52	082	Vulpix	Vulpix	Fire
53	083	Ninetales	Ninetales	Fire
54	084	Pikachu	Pikachu	Electric
55	085	Raichu	Raichu	Electric
56	086	MissingNo.	MissingNo. (Delibird)	Bird	Normal
57	087	MissingNo.	MissingNo. (Mantine)	Bird	Normal
58	088	Dratini	Dratini	Dragon
59	089	Dragonair	Dragonair	Dragon
5A	090	Kabuto	Kabuto	Rock	Water
5B	091	Kabutops	Kabutops	Rock	Water
5C	092	Horsea	Horsea	Water
5D	093	Seadra	Seadra	Water
5E	094	MissingNo.	MissingNo. (Skarmory)	Bird	Normal
5F	095	MissingNo.	MissingNo. (Houndour)	Bird	Normal
60	096	Sandshrew	Sandshrew	Ground
61	097	Sandslash	Sandslash	Ground
62	098	Omanyte	Omanyte	Rock	Water
63	099	Omastar	Omastar	Rock	Water
64	100	Jigglypuff	Jigglypuff	Normal
65	101	Wigglytuff	Wigglytuff	Normal
66	102	Eevee	Eevee	Normal
67	103	Flareon	Flareon	Fire
68	104	Jolteon	Jolteon	Electric
69	105	Vaporeon	Vaporeon	Water
6A	106	Machop	Machop	Fighting
6B	107	Zubat	Zubat	Poison	Flying
6C	108	Ekans	Ekans	Poison
6D	109	Paras	Paras	Bug	Grass
6E	110	Poliwhirl	Poliwhirl	Water
6F	111	Poliwrath	Poliwrath	Water	Fighting
70	112	Weedle	Weedle	Bug	Poison
71	113	Kakuna	Kakuna	Bug	Poison
72	114	Beedrill	Beedrill	Bug	Poison
73	115	MissingNo.	MissingNo. (Houndoom)	Bird	Normal
74	116	Dodrio	Dodrio	Normal	Flying
75	117	Primeape	Primeape	Fighting
76	118	Dugtrio	Dugtrio	Ground
77	119	Venomoth	Venomoth	Bug	Poison
78	120	Dewgong	Dewgong	Water	Ice
79	121	MissingNo.	MissingNo. (Kingdra)	Bird	Normal
7A	122	MissingNo.	MissingNo. (Phanpy)	Bird	Normal
7B	123	Caterpie	Caterpie	Bug
7C	124	Metapod	Metapod	Bug
7D	125	Butterfree	Butterfree	Bug	Flying
7E	126	Machamp	Machamp	Fighting
7F	127	MissingNo.	MissingNo. (Donphan)	Bird	Normal
80	128	Golduck	Golduck	Water
81	129	Hypno	Hypno	Psychic
82	130	Golbat	Golbat	Poison	Flying
83	131	Mewtwo	Mewtwo	Psychic
84	132	Snorlax	Snorlax	Normal
85	133	Magikarp	Magikarp	Water
86	134	MissingNo.	MissingNo. (Porygon2)	Bird	Normal
87	135	MissingNo.	MissingNo. (Stantler)	Bird	Normal
88	136	Muk	Muk	Poison
89	137	MissingNo.	MissingNo. (Smeargle)	Bird	Normal
8A	138	Kingler	Kingler	Water
8B	139	Cloyster	Cloyster	Water	Ice
8C	140	MissingNo.	MissingNo. (Tyrogue)	Bird	Normal
8D	141	Electrode	Electrode	Electric
8E	142	Clefable	Clefable	Normal
8F	143	Weezing	Weezing	Poison
90	144	Persian	Persian	Normal
91	145	Marowak	Marowak	Ground
92	146	MissingNo.	MissingNo. (Hitmontop)	Bird	Normal
93	147	Haunter	Haunter	Ghost	Poison
94	148	Abra	Abra	Psychic
95	149	Alakazam	Alakazam	Psychic
96	150	Pidgeotto	Pidgeotto	Normal	Flying
97	151	Pidgeot	Pidgeot	Normal	Flying
98	152	Starmie	Starmie	Water	Psychic
99	153	Bulbasaur	Bulbasaur	Grass	Poison
9A	154	Venusaur	Venusaur	Grass	Poison
9B	155	Tentacruel	Tentacruel	Water	Poison
9C	156	MissingNo.	MissingNo. (Smoochum)	Bird	Normal
9D	157	Goldeen	Goldeen	Water
9E	158	Seaking	Seaking	Water
9F	159	MissingNo.	MissingNo. (Elekid)	Bird	Normal
A0	160	MissingNo.	MissingNo. (Magby)	Bird	Normal
A1	161	MissingNo.	MissingNo. (Miltank)	Bird	Normal
A2	162	MissingNo.	MissingNo. (Blissey)	Bird	Normal
A3	163	Ponyta	Ponyta	Fire
A4	164	Rapidash	Rapidash	Fire
A5	165	Rattata	Rattata	Normal
A6	166	Raticate	Raticate	Normal
A7	167	Nidorino	Nidorino	Poison
A8	168	Nidorina	Nidorina	Poison
A9	169	Geodude	Geodude	Rock	Ground
AA	170	Porygon	Porygon	Normal
AB	171	Aerodactyl	Aerodactyl	Rock	Flying
AC	172	MissingNo.	MissingNo. (Raikou)	Bird	Normal
AD	173	Magnemite	Magnemite	Electric
AE	174	MissingNo.	MissingNo. (Entei)	Bird	Normal
AF	175	MissingNo.	MissingNo. (Suicune)	Bird	Normal
B0	176	Charmander	Charmander	Fire
B1	177	Squirtle	Squirtle	Water
B2	178	Charmeleon	Charmeleon	Fire
B3	179	Wartortle	Wartortle	Water
B4	180	Charizard	Charizard	Fire	Flying
B5	181	MissingNo.	MissingNo. (Larvitar)	Bird	Normal
B6	182	MissingNo.	MissingNo. Kabutops Fossil (Pupitar)	Bird	Normal
B7	183	MissingNo.	MissingNo. Aerodactyl Fossil (Tyranitar)	Bird	Normal
B8	184	MissingNo.	MissingNo. Ghost (Lugia)	Bird	Normal
B9	185	Oddish	Oddish	Grass	Poison
BA	186	Gloom	Gloom	Grass	Poison
BB	187	Vileplume	Vileplume	Grass	Poison
BC	188	Bellsprout	Bellsprout	Grass	Poison
BD	189	Weepinbell	Weepinbell	Grass	Poison
BE	190	Victreebel	Victreebel	Grass	Poison
"""

POKEMON_MAP = {}

for line in POKEMON_RAW.strip().split("\n"):
    parts = line.split("\t")
    decimal_index = int(parts[0], 16)
    name = parts[2]
    POKEMON_MAP[decimal_index] = name

# Output the dictionary
for key in sorted(POKEMON_MAP.keys()):
    print(f"{key}: '{POKEMON_MAP[key]}'")

LOCATION_MAP = {
    0: "Pallet Town",
    1: "Viridian City",
    2: "Pewter City",
    3: "Cerulean City",
    4: "Lavender Town",
    5: "Vermilion City",
    6: "Celadon City",
    7: "Fuchsia City",
    8: "Cinnabar Island",
    9: "Pokémon League",
    10: "Saffron City",
    11: "Unused Fly location",
    12: "Route 1",
    13: "Route 2",
    14: "Route 3",
    15: "Route 4",
    16: "Route 5",
    17: "Route 6",
    18: "Route 7",
    19: "Route 8",
    20: "Route 9",
    21: "Route 10",
    22: "Route 11",
    23: "Route 12",
    24: "Route 13",
    25: "Route 14",
    26: "Route 15",
    27: "Route 16",
    28: "Route 17",
    29: "Route 18",
    30: "Sea Route 19",
    31: "Sea Route 20",
    32: "Sea Route 21",
    33: "Route 22",
    34: "Route 23",
    35: "Route 24",
    36: "Route 25",
    37: "Red's house (first floor)",
    38: "Red's house (second floor)",
    39: "Blue's house",
    40: "Professor Oak's Lab",
    41: "Pokémon Center (Viridian City)",
    42: "Poké Mart (Viridian City)",
    43: "School (Viridian City)",
    44: "House 1 (Viridian City)",
    45: "Gym (Viridian City)",
    46: "Diglett's Cave (Route 2 entrance)",
    47: "Gate (Viridian City/Pewter City) (Route 2)",
    48: "Oak's Aide House 1 (Route 2)",
    49: "Gate (Route 2)",
    50: "Gate (Route 2/Viridian Forest) (Route 2)",
    51: "Viridian Forest",
    52: "Pewter Museum (floor 1)",
    53: "Pewter Museum (floor 2)",
    54: "Gym (Pewter City)",
    55: "House with disobedient Nidoran♂ (Pewter City)",
    56: "Poké Mart (Pewter City)",
    57: "House with two Trainers (Pewter City)",
    58: "Pokémon Center (Pewter City)",
    59: "Mt. Moon (Route 3 entrance)",
    60: "Mt. Moon",
    61: "Mt. Moon",
    62: "Invaded house (Cerulean City)",
    63: "Poliwhirl for Jynx trade house (Red/Blue) Bulbasaur adoption house (Yellow)",
    64: "Pokémon Center (Cerulean City)",
    65: "Gym (Cerulean City)",
    66: "Bike Shop (Cerulean City)",
    67: "Poké Mart (Cerulean City)",
    68: "Pokémon Center (Route 4)",
    69: "Invaded house - alternative music (Cerulean City)",
    70: "Saffron City Gate (Route 5)",
    71: "Entrance to Underground Path (Route 5)",
    72: "Daycare Center (Route 5)",
    73: "Saffron City Gate (Route 6)",
    74: "Entrance to Underground Path (Route 6)",
    75: "Entrance to Underground Path (alternative music) (Route 6)",
    76: "Saffron City Gate (Route 7)",
    77: "Entrance to Underground Path (Route 7)",
    78: "Entrance to Underground Path (unused) (Route 7)",
    79: "Saffron City Gate (Route 8)",
    80: "Entrance to Underground Path (Route 8)",
    81: "Pokémon Center (Rock Tunnel)",
    82: "Rock Tunnel",
    83: "Power Plant",
    84: "Gate 1F (Route 11-Route 12)",
    85: "Diglett's Cave (Vermilion City entrance)",
    86: "Gate 2F (Route 11-Route 12)",
    87: "Gate (Route 12-Route 13)",
    88: "Sea Cottage",
    89: "Pokémon Center (Vermilion City)",
    90: "Pokémon Fan Club (Vermilion City)",
    91: "Poké Mart (Vermilion City)",
    92: "Gym (Vermilion City)",
    93: "House with Pidgey (Vermilion City)",
    94: "Vermilion Harbor (Vermilion City)",
    95: "S.S. Anne 1F",
    96: "S.S. Anne 2F",
    97: "S.S. Anne 3F",
    98: "S.S. Anne B1F",
    99: "S.S. Anne (Deck)",
    100: "S.S. Anne (Kitchen)",
    101: "S.S. Anne (Captain's room)",
    102: "S.S. Anne 1F (Gentleman's room)",
    103: "S.S. Anne 2F (Gentleman's room)",
    104: "S.S. Anne B1F (Sailor/Fisherman's room)",
    105: "Unused (Victory Road)",
    106: "Unused (Victory Road)",
    107: "Unused (Victory Road)",
    108: "Victory Road (Route 23 entrance)",
    109: "Unused (Pokémon League)",
    110: "Unused (Pokémon League)",
    111: "Unused (Pokémon League)",
    112: "Unused (Pokémon League)",
    113: "Lance's Elite Four room",
    114: "Unused (Pokémon League)",
    115: "Unused (Pokémon League)",
    116: "Unused (Pokémon League)",
    117: "Unused (Pokémon League)",
    118: "Hall of Fame",
    119: "Underground Path (Route 5-Route 6)",
    120: "Blue (Champion)'s room",
    121: "Underground Path (Route 7-Route 8)",
    122: "Celadon Department Store 1F",
    123: "Celadon Department Store 2F",
    124: "Celadon Department Store 3F",
    125: "Celadon Department Store 4F",
    126: "Celadon Department Store Rooftop Square",
    127: "Celadon Department Store Lift",
    128: "Celadon Mansion 1F",
    129: "Celadon Mansion 2F",
    130: "Celadon Mansion 3F",
    131: "Celadon Mansion 4F",
    132: "Celadon Mansion 4F (Eevee building)",
    133: "Pokémon Center (Celadon City)",
    134: "Gym (Celadon City)",
    135: "Rocket Game Corner (Celadon City)",
    136: "Celadon Department Store 5F",
    137: "Prize corner (Celadon City)",
    138: "Restaurant (Celadon City)",
    139: "House with Team Rocket members (Celadon City)",
    140: "Hotel (Celadon City)",
    141: "Pokémon Center (Lavender Town)",
    142: "Pokémon Tower 1F",
    143: "Pokémon Tower 2F",
    144: "Pokémon Tower 3F",
    145: "Pokémon Tower 4F",
    146: "Pokémon Tower 5F",
    147: "Pokémon Tower 6F",
    148: "Pokémon Tower 7F",
    149: "Mr. Fuji's house (Lavender Town)",
    150: "Poké Mart (Lavender Town)",
    151: "House with NPC discussing Cubone's mother",
    152: "Poké Mart (Fuchsia City)",
    153: "House with NPCs discussing Bill (Fuchsia City)",
    154: "Pokémon Center (Fuchsia City)",
    155: "Warden's house (Fuchsia City)",
    156: "Safari Zone gate (Fuchsia City)",
    157: "Gym (Fuchsia City)",
    158: "House with NPCs discussing Baoba (Fuchsia City)",
    159: "Seafoam Islands",
    160: "Seafoam Islands",
    161: "Seafoam Islands",
    162: "Seafoam Islands",
    163: "Vermilion City Fishing Brother",
    164: "Fuchsia City Fishing Brother",
    165: "Pokémon Mansion (1F)",
    166: "Gym (Cinnabar Island)",
    167: "Pokémon Lab (Cinnabar Island)",
    168: "Pokémon Lab - Trade room (Cinnabar Island)",
    169: "Pokémon Lab - Room with scientists (Cinnabar Island)",
    170: "Pokémon Lab - Fossil resurrection room (Cinnabar Island)",
    171: "Pokémon Center (Cinnabar Island)",
    172: "Poké Mart (Cinnabar Island)",
    173: "Poké Mart - alternative music (Cinnabar Island)",
    174: "Pokémon Center (Indigo Plateau)",
    175: "Copycat's house 1F (Saffron City)",
    176: "Copycat's house 2F (Saffron City)",
    177: "Fighting Dojo (Saffron City)",
    178: "Gym (Saffron City)",
    179: "House with Pidgey (Saffron City)",
    180: "Poké Mart (Saffron City)",
    181: "Silph Co. 1F",
    182: "Pokémon Center (Saffron City)",
    183: "Mr. Psychic's house (Saffron City)",
    184: "Gate 1F (Route 15)",
    185: "Gate 2F (Route 15)",
    186: "Gate 1F (Cycling Road) (Route 16)",
    187: "Gate 2F (Cycling Road) (Route 16)",
    188: "Secret house (Cycling Road) (Route 16)",
    189: "Route 12 Fishing Brother",
    190: "Gate 1F (Route 18)",
    191: "Gate 2F (Route 18)",
    192: "Seafoam Islands",
    193: "Badges check gate (Route 22)",
    194: "Victory Road",
    195: "Gate 2F (Route 12)",
    196: "House with NPC and HM moves advice (Vermilion City)",
    197: "Diglett's Cave",
    198: "Victory Road",
    199: "Team Rocket Hideout (B1F)",
    200: "Team Rocket Hideout (B2F)",
    201: "Team Rocket Hideout (B3F)",
    202: "Team Rocket Hideout (B4F)",
    203: "Team Rocket Hideout (Lift)",
    204: "Unused (Team Rocket Hideout)",
    205: "Unused (Team Rocket Hideout)",
    206: "Unused (Team Rocket Hideout)",
    207: "Silph Co. (2F)",
    208: "Silph Co. (3F)",
    209: "Silph Co. (4F)",
    210: "Silph Co. (5F)",
    211: "Silph Co. (6F)",
    212: "Silph Co. (7F)",
    213: "Silph Co. (8F)",
    214: "Pokémon Mansion (2F)",
    215: "Pokémon Mansion (3F)",
    216: "Pokémon Mansion (B1F)",
    217: "Safari Zone (Area 1)",
    218: "Safari Zone (Area 2)",
    219: "Safari Zone (Area 3)",
    220: "Safari Zone (Entrance)",
    221: "Safari Zone (Rest house 1)",
    222: "Safari Zone (Prize house)",
    223: "Safari Zone (Rest house 2)",
    224: "Safari Zone (Rest house 3)",
    225: "Safari Zone (Rest house 4)",
    226: "Cerulean Cave",
    227: "Cerulean Cave 1F",
    228: "Cerulean Cave B1F",
    229: "Name Rater's house (Lavender Town)",
    230: "Cerulean City (Gym Badge man)",
    231: "Unused (Rock Tunnel)",
    232: "Rock Tunnel",
    233: "Silph Co. 9F",
    234: "Silph Co. 10F",
    235: "Silph Co. 11F",
    236: "Silph Co. Lift",
    237: "(Invalid)",
    238: "(Invalid)",
    239: "Cable Club Trade Center(*)",
    240: "Cable Club Colosseum(*)",
    241: "(Invalid)",
    242: "(Invalid)",
    243: "(Invalid)",
    244: "(Invalid)",
    245: "Lorelei's room",
    246: "Bruno's room",
    247: "Agatha's room"
}

app = Flask(__name__)

# Route to retrieve a PNG screenshot of the current emulator screen.
@app.route("/screenshot", methods=["GET"])
def screenshot():
    # Grab the PIL image from the current PyBoy screen
    screen_image = pyboy.screen.image
    # Save it to an in-memory buffer as PNG
    img_io = io.BytesIO()
    screen_image.save(img_io, "PNG")
    img_io.seek(0)

    base64_string = base64.b64encode(img_io.getvalue()).decode("utf-8")
    
    return jsonify({"screenshot": base64_string})

# Route to press or release a button
# JSON body expected: {"button": "<button_name>", "action": "press" or "release"}
@app.route("/button", methods=["POST"])
def button():
    data = request.get_json(force=True)
    button_name = data.get("button", "").lower()
    action = data.get("action", "").lower()
    
    # Validate input
    if button_name not in BUTTON_MAP_PRESS:
        return jsonify({"error": f"Unknown button '{button_name}'"}), 400
    if action not in ("press", "release"):
        return jsonify({"error": "Action must be 'press' or 'release'."}), 400
    
    # Send the appropriate input event
    if action == "press":
        pyboy.send_input(BUTTON_MAP_PRESS[button_name])
        pyboy.send_input(BUTTON_MAP_RELEASE[button_name], 10)
    else:  # release
        pyboy.send_input(BUTTON_MAP_RELEASE[button_name])

    return jsonify({"status": "ok"})

@app.route("/game_state", methods=["GET"])
def game_state():
    location_value = pyboy.memory[0xD35E]
    location_str = LOCATION_MAP.get(location_value, "Unknown")

    pokemon_roster = []
    pokemon_count = pyboy.memory[0xD163]

    for i in range(pokemon_count):
        species_id = pyboy.memory[0xD164 + i]
        pokemon_name = POKEMON_MAP.get(species_id, "Unknown")
        hp_low = pyboy.memory[0xD189 + (i * 2)]
        hp_high = pyboy.memory[0xD189 + (i * 2) + 1]
        current_hp = hp_low | (hp_high << 8)

        pokemon_roster.append({
            "name": pokemon_name,
            "hp": current_hp
        })

    # Player position
    player_x = pyboy.memory[0xD362]
    player_y = pyboy.memory[0xD361]

    # Player Direction
    direction_value = pyboy.memory[0xC102]
    direction_map = {0x00: "down", 0x04: "up", 0x08: "left", 0x0C: "right"}
    facing_direction = direction_map.get(direction_value, "unknown")

    # Get walkable tiles based on the reference implementation
    walkable_tiles_indexes = []
    collision_ptr = pyboy.memory[0xD530] + (pyboy.memory[0xD531] << 8)
    tileset_type = pyboy.memory[0xFFD7]
    
    # Check for grass tiles in outdoor tilesets
    if tileset_type > 0:
        grass_tile_index = pyboy.memory[0xD535]
        if grass_tile_index != 0xFF:
            walkable_tiles_indexes.append(grass_tile_index + 0x100)
    
    # Get walkable tile indexes from collision data
    for i in range(0x180):  # Maximum number of tile entries
        tile_index = pyboy.memory[collision_ptr + i]
        if tile_index == 0xFF:
            break  # End of walkable tiles list
        else:
            walkable_tiles_indexes.append(tile_index + 0x100)
    
    # Get the tilemap from VRAM
    TILEMAP_START = 0xC3A0
    MAP_WIDTH = 20
    MAP_HEIGHT = 18
    
    def get_tile_at(x, y):
        if 0 <= x < MAP_WIDTH and 0 <= y < MAP_HEIGHT:
            # Get the tile ID at this position
            tile_index = y * MAP_WIDTH + x
            return pyboy.memory[TILEMAP_START + tile_index]
        return 0  # Default tile ID for out-of-bounds
    
    def is_walkable(x, y):
        if 0 <= x < MAP_WIDTH and 0 <= y < MAP_HEIGHT:
            # In Pokemon, only bottom-left tiles in 2x2 grid blocks determine walkability
            # Convert from player coordinates to tilemap coordinates
            # We need to find which 2x2 block this position corresponds to
            block_x = x // 2
            block_y = y // 2
            
            # Get the bottom-left tile of this 2x2 block
            bottom_left_x = block_x * 2
            bottom_left_y = block_y * 2 + 1
            
            # Get the tile ID at the bottom-left position
            tile_id = get_tile_at(bottom_left_x, bottom_left_y)
            
            # Check if this tile ID is in the walkable_tiles_indexes list
            return (tile_id + 0x100) in walkable_tiles_indexes
        return False
    
    # Calculate walkable tiles in all four directions
    walkable_tiles = {
        "up": is_walkable(player_x, player_y - 1),
        "down": is_walkable(player_x, player_y + 1),
        "left": is_walkable(player_x - 1, player_y),
        "right": is_walkable(player_x + 1, player_y)
    }

    # Interaction tile in front of player
    delta = {"up": (0, -1), "down": (0, 1), "left": (-1, 0), "right": (1, 0)}
    dx, dy = delta.get(facing_direction, (0, 0))
    front_x = player_x + dx
    front_y = player_y + dy

    interaction_in_front = not is_walkable(front_x, front_y)


    return jsonify({
        "location": location_str,
        "pokemon_roster": pokemon_roster,
        "player_position": {"x": player_x, "y": player_y},
        "facing_direction": facing_direction,
        "interaction_in_front": interaction_in_front,
        "walkable_tiles": walkable_tiles
    })

if __name__ == "__main__":
    flask_thread = threading.Thread(target=lambda: app.run(host="127.0.0.1", port=5000, threaded=True), daemon=True)
    flask_thread.start()
    
    # Run PyBoy in the main thread
    while True:
        pyboy.tick()