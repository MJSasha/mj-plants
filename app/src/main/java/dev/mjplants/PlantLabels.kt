package dev.mjplants

internal data class PlantLabel(val title: String, val query: String)

// One entry per output neuron in Verdant species_head order. Some outputs refer to a genus.
// The query is a starting point for the online search, never a source of care advice.
internal val plantLabels = listOf(
    PlantLabel("Юкка", "Yucca"), // yucca
    PlantLabel("Росянка", "Drosera"), // sundew
    PlantLabel("Плющ обыкновенный", "Hedera helix"), // english-ivy
    PlantLabel("Тилландсия", "Tillandsia"), // air-plant-tillandsia
    PlantLabel("Агава", "Agave"), // agave
    PlantLabel("Адиантум", "Adiantum"), // maidenhair-fern
    PlantLabel("Герань", "Geranium"), // geranium
    PlantLabel("Мята", "Mentha"), // mint
    PlantLabel("Нарцисс", "Narcissus"), // narcissus
    PlantLabel("Ландыш", "Convallaria"), // lily-of-the-valley
    PlantLabel("Бегония цветущая", "Begonia"), // begonia-flowering
    PlantLabel("Каланхоэ", "Kalanchoe"), // kalanchoe
    PlantLabel("Пеперомия", "Peperomia"), // peperomia
    PlantLabel("Тюльпан", "Tulipa"), // tulip
    PlantLabel("Цикламен", "Cyclamen"), // cyclamen
    PlantLabel("Традесканция приречная", "Tradescantia fluminensis"), // tradescantia-fluminensis
    PlantLabel("Жасмин", "Jasminum"), // jasmine
    PlantLabel("Антуриум", "Anthurium"), // anthurium-flamingo
    PlantLabel("Эониум", "Aeonium"), // aeonium
    PlantLabel("Шеффлера", "Schefflera"), // schefflera
    PlantLabel("Розмарин", "Salvia rosmarinus"), // rosemary
    PlantLabel("Эхмея полосатая", "Aechmea fasciata"), // urn-plant
    PlantLabel("Алоказия амазонская", "Alocasia amazonica"), // alocasia-amazonica
    PlantLabel("Колоказия", "Colocasia"), // colocasia
    PlantLabel("Платицериум", "Platycerium"), // staghorn-fern
    PlantLabel("Фикус Гинсенг", "Ficus microcarpa"), // ficus-ginseng
    PlantLabel("Эхеверия", "Echeveria"), // echeveria
    PlantLabel("Гибискус", "Hibiscus"), // hibiscus
    PlantLabel("Ксантосома", "Xanthosoma"), // xanthosoma
    PlantLabel("Гузмания", "Guzmania"), // bromeliad-guzmania
    PlantLabel("Даваллия", "Davallia"), // rabbits-foot-fern
    PlantLabel("Непентес", "Nepenthes"), // pitcher-plant-nepenthes
    PlantLabel("Эпипремнум золотистый", "Epipremnum aureum"), // pothos-golden
    PlantLabel("Рипсалис", "Rhipsalis"), // mistletoe-cactus
    PlantLabel("Хризантема", "Chrysanthemum"), // chrysanthemum-pot
    PlantLabel("Алоэ вера", "Aloe vera"), // aloe-vera
    PlantLabel("Каладиум", "Caladium"), // caladium
    PlantLabel("Монстера деликатесная", "Monstera deliciosa"), // monstera-deliciosa
    PlantLabel("Фикус карликовый", "Ficus pumila"), // creeping-fig
    PlantLabel("Стрептокарпус", "Streptocarpus"), // streptocarpus
    PlantLabel("Сингониум ножколистный", "Syngonium podophyllum"), // syngonium-podophyllum
    PlantLabel("Кротон", "Codiaeum variegatum"), // croton
    PlantLabel("Фикус Бенджамина", "Ficus benjamina"), // weeping-fig
    PlantLabel("Диффенбахия", "Dieffenbachia"), // dieffenbachia
    PlantLabel("Толстянка овальная", "Crassula ovata"), // jade-plant
    PlantLabel("Бальзамин", "Impatiens"), // impatiens
    PlantLabel("Сансевиерия трёхполосная", "Dracaena trifasciata"), // snake-plant
    PlantLabel("Амариллис", "Amaryllis"), // amaryllis
    PlantLabel("Традесканция зебрина", "Tradescantia zebrina"), // tradescantia-zebrina
    PlantLabel("Колеус", "Coleus"), // coleus
    PlantLabel("Традесканция бледная", "Tradescantia pallida"), // wandering-jew-purple
    PlantLabel("Гиацинт", "Hyacinthus"), // hyacinth
    PlantLabel("Цикас поникающий", "Cycas revoluta"), // sago-palm
    PlantLabel("Стрелиция", "Strelitzia"), // bird-of-paradise
    PlantLabel("Аспарагус", "Asparagus"), // asparagus-fern
    PlantLabel("Фаленопсис", "Phalaenopsis"), // orchid-phalaenopsis
    PlantLabel("Хлорофитум хохлатый", "Chlorophytum comosum"), // spider-plant
    PlantLabel("Филодендрон Селло", "Thaumatophyllum bipinnatifidum"), // philodendron-selloum
    PlantLabel("Фикус каучуконосный", "Ficus elastica"), // rubber-plant
    PlantLabel("Пуансеттия", "Euphorbia pulcherrima"), // poinsettia
    PlantLabel("Пеллея круглолистная", "Pellaea rotundifolia"), // button-fern
    PlantLabel("Шеффлера древовидная", "Schefflera arboricola"), // umbrella-tree-dwarf
    PlantLabel("Асплениум гнездовой", "Asplenium nidus"), // birds-nest-fern
    PlantLabel("Драцена душистая", "Dracaena fragrans"), // dracaena-fragrans
    PlantLabel("Спатифиллум", "Spathiphyllum"), // peace-lily
    PlantLabel("Гипоэстес", "Hypoestes"), // polka-dot-plant
    PlantLabel("Калатея", "Calathea"), // calathea
    PlantLabel("Опунция мелковолосистая", "Opuntia microdasys"), // bunny-ears-cactus
    PlantLabel("Гардения", "Gardenia"), // gardenia
    PlantLabel("Диффенбахия", "Dieffenbachia"), // dumb-cane
    PlantLabel("Базилик", "Ocimum basilicum"), // basil
    PlantLabel("Хризалидокарпус желтоватый", "Dypsis lutescens"), // areca-palm
    PlantLabel("Филодендрон сердцелистный", "Philodendron hederaceum"), // philodendron-heartleaf
    PlantLabel("Кислица треугольная", "Oxalis triangularis"), // purple-shamrock
    PlantLabel("Каланхоэ Блоссфельда", "Kalanchoe blossfeldiana"), // kalanchoe-blossfeldiana
    PlantLabel("Ливистона китайская", "Livistona chinensis"), // chinese-fan-palm
    PlantLabel("Нефролепис возвышенный", "Nephrolepis exaltata"), // boston-fern
    PlantLabel("Неорегелия", "Neoregelia"), // bromeliad-neoregelia
    PlantLabel("Антуриум Андре", "Anthurium andraeanum"), // anthurium-andraeanum
    PlantLabel("Венерина мухоловка", "Dionaea muscipula"), // venus-flytrap
    PlantLabel("Аглаонема", "Aglaonema"), // aglaonema
    PlantLabel("Хавортия", "Haworthia"), // haworthia
    PlantLabel("Кливия", "Clivia"), // clivia
    PlantLabel("Эхинокактус Грузона", "Echinocactus grusonii"), // golden-barrel-cactus
    PlantLabel("Монстера Адансона", "Monstera adansonii"), // monstera-adansonii
    PlantLabel("Пахира водная", "Pachira aquatica"), // money-tree
    PlantLabel("Шлюмбергера", "Schlumbergera"), // christmas-cactus
    PlantLabel("Гастерия", "Gasteria"), // gasteria
    PlantLabel("Хойя мясистая", "Hoya carnosa"), // hoya-carnosa
    PlantLabel("Монстера дубиа", "Monstera dubia"), // monstera-dubia
    PlantLabel("Бокарнея отогнутая", "Beaucarnea recurvata"), // ponytail-palm
    PlantLabel("Замиокулькас", "Zamioculcas zamiifolia"), // zz-plant
    PlantLabel("Строманта", "Stromanthe"), // stromanthe
    PlantLabel("Фикус лировидный", "Ficus lyrata"), // fiddle-leaf-fig
    PlantLabel("Плектрантус", "Plectranthus"), // swedish-ivy
    PlantLabel("Филодендрон краснеющий", "Philodendron erubescens"), // philodendron-erubescens
    PlantLabel("Сансевиерия цилиндрическая", "Dracaena angolensis"), // sansevieria-cylindrica
    PlantLabel("Пилея Кадье", "Pilea cadierei"), // aluminum-plant
    PlantLabel("Молочай трёхгранный", "Euphorbia trigona"), // euphorbia-trigona
    PlantLabel("Ктенанта", "Ctenanthe"), // ctenanthe
    PlantLabel("Литопс", "Lithops"), // lithops
    PlantLabel("Бегония пятнистая", "Begonia maculata"), // begonia-maculata
    PlantLabel("Аглаонема красная", "Aglaonema"), // chinese-evergreen-red
    PlantLabel("Эхмея", "Aechmea"), // bromeliad-aechmea
    PlantLabel("Аспидистра", "Aspidistra"), // cast-iron-plant
    PlantLabel("Драцена окаймлённая", "Dracaena marginata"), // dracaena-marginata
    PlantLabel("Драцена Сандера", "Dracaena sanderiana"), // lucky-bamboo
    PlantLabel("Пеперомия туполистная", "Peperomia obtusifolia"), // peperomia-obtusifolia
    PlantLabel("Хавортия полосатая", "Haworthiopsis fasciata"), // haworthia-zebra
    PlantLabel("Маранта", "Maranta"), // prayer-plant-maranta
)
