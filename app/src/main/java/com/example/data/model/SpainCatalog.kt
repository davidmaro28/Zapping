package com.example.data.model

object SpainCatalog {

    val defaultRadioStations: List<MediaChannel> = listOf(
        // Noticias y generalistas
        MediaChannel(
            id = "cope",
            name = "Cadena COPE",
            subtitle = "Información y deporte nacional",
            streamUrl = "https://flucast03-h-cloud.flumotion.com/cope/net1.mp3",
            channelType = ChannelType.RADIO,
            category = "Noticias",
            accentColorHex = 0xFF005DAA,
            badgeShort = "COPE",
            logoUrl = "https://graph.facebook.com/COPE/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "cadena_ser",
            name = "Cadena SER",
            subtitle = "Generalista, actualidad y tertulias",
            streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/CADENASER.mp3",
            channelType = ChannelType.RADIO,
            category = "Noticias",
            accentColorHex = 0xFFE6A100,
            badgeShort = "SER",
            logoUrl = "https://graph.facebook.com/cadenaser/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "esradio",
            name = "esRadio",
            subtitle = "Actualidad y opinión · Libertad Digital",
            streamUrl = "https://libertaddigital-radio-live1.flumotion.com/libertaddigital/ld-live1-high.mp3",
            channelType = ChannelType.RADIO,
            category = "Noticias",
            accentColorHex = 0xFF1F4E79,
            badgeShort = "esR",
            logoUrl = "https://graph.facebook.com/esradio/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "onda_cero",
            name = "Onda Cero",
            subtitle = "Actualidad y magacines · Atresmedia",
            streamUrl = "https://atres-live.ondacero.es/live/ondacero/bitrate_1.m3u8",
            channelType = ChannelType.RADIO,
            category = "Noticias",
            accentColorHex = 0xFF007A33,
            badgeShort = "OC",
            logoUrl = "https://graph.facebook.com/ondacero/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "rne_4",
            name = "Ràdio 4 RNE",
            subtitle = "Actualidad y cultura en catalán · RTVE",
            streamUrl = "https://rtvelivestream.rtve.es/rtvesec/rne/rne_r4_main.m3u8",
            channelType = ChannelType.RADIO,
            category = "Noticias",
            accentColorHex = 0xFFB03A2E,
            badgeShort = "R4",
            logoUrl = "https://pbs.twimg.com/profile_images/1849411372498530304/xy9er_VU_200x200.jpg"
        ),
        MediaChannel(
            id = "rne_5",
            name = "RNE Radio 5",
            subtitle = "Todo noticias 24h · RTVE",
            streamUrl = "https://rtvelivestream.rtve.es/rtvesec/rne/rne_r5_madrid_main.m3u8",
            channelType = ChannelType.RADIO,
            category = "Noticias",
            accentColorHex = 0xFFC0392B,
            badgeShort = "R5",
            logoUrl = "https://pbs.twimg.com/profile_images/2116820353640964096/JDGVKMUL_200x200.jpg"
        ),
        MediaChannel(
            id = "rne_exterior",
            name = "RNE Radio Exterior",
            subtitle = "Emisión internacional · RTVE",
            streamUrl = "https://rtvelivestream.rtve.es/rtvesec/rne/rne_re_main.m3u8",
            channelType = ChannelType.RADIO,
            category = "Noticias",
            accentColorHex = 0xFF7D3C98,
            badgeShort = "REE",
            logoUrl = "https://assets.radioplayer.org/724/724505/600/600/kywx5mfr.png"
        ),
        MediaChannel(
            id = "rne_1",
            name = "RNE Radio Nacional",
            subtitle = "Informativos y actualidad · RTVE",
            streamUrl = "https://rtvelivestream.rtve.es/rtvesec/rne/rne_r1_main.m3u8",
            channelType = ChannelType.RADIO,
            category = "Noticias",
            accentColorHex = 0xFFD9531E,
            badgeShort = "RNE",
            logoUrl = "https://graph.facebook.com/radionacionalrne/picture?width=200&height=200"
        ),

        // Música
        MediaChannel(
            id = "cadena_100",
            name = "Cadena 100",
            subtitle = "Éxitos pop y rock · Ábside Media",
            streamUrl = "https://cadena100-cope.flumotion.com/playlist.m3u8",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFF0096D6,
            badgeShort = "C100",
            logoUrl = "https://graph.facebook.com/CADENA100/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "cadena_dial",
            name = "Cadena Dial",
            subtitle = "Música en español · PRISA",
            streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/CADENADIAL.mp3",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFF1E8449,
            badgeShort = "CD",
            logoUrl = "https://graph.facebook.com/cadenadial/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "canal_fiesta",
            name = "Canal Fiesta Radio",
            subtitle = "Fórmula musical · RTVA",
            streamUrl = "https://rtva-live-radio.flumotion.com/rtva/cfr.mp3",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFF239B56,
            badgeShort = "CFR",
            logoUrl = "https://pbs.twimg.com/profile_images/2014607361843793920/uKfZnuel_200x200.jpg"
        ),
        MediaChannel(
            id = "flaix_fm",
            name = "Flaix FM",
            subtitle = "Electrónica y dance · Grup Flaix",
            streamUrl = "https://stream.flaixfm.cat/icecast",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFFD81B60,
            badgeShort = "FLX",
            logoUrl = "https://pbs.twimg.com/profile_images/1051761197127745541/whMnn4_K_200x200.jpg"
        ),
        MediaChannel(
            id = "flaixbac",
            name = "Flaixbac",
            subtitle = "Éxitos actuales en catalán y pop",
            streamUrl = "https://stream.flaixbac.cat/icecast",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFFE91E63,
            badgeShort = "FBAC",
            logoUrl = "https://pbs.twimg.com/profile_images/1164926188307001344/PtDeZDOO_200x200.jpg"
        ),
        MediaChannel(
            id = "gaztea",
            name = "Gaztea",
            subtitle = "Música joven y actualidad · EITB",
            streamUrl = "https://multimedia.eitb.eus/live-content/gaztea-hls/master.m3u8",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFF00ACC1,
            badgeShort = "GZT",
            logoUrl = "https://graph.facebook.com/gaztea/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "hit_fm",
            name = "Hit FM",
            subtitle = "Novedades internacionales · Grupo KISS",
            streamUrl = "https://kissfm.kissfmradio.cires21.com/hitfm.mp3",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFFE53935,
            badgeShort = "HIT",
            logoUrl = "https://graph.facebook.com/hitfm.es/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "kiss_fm",
            name = "Kiss FM",
            subtitle = "Clásicos pop y baladas · Grupo KISS",
            streamUrl = "https://kissfm.kissfmradio.cires21.com/kissfm.mp3",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFFC2185B,
            badgeShort = "KISS",
            logoUrl = "https://graph.facebook.com/kissfm.es/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "loca_fm",
            name = "Loca FM",
            subtitle = "Dance, house y remember",
            streamUrl = "https://s3.we4stream.com:2020/stream/locafm",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFF5E35B1,
            badgeShort = "LOCA",
            logoUrl = "https://graph.facebook.com/LocaFmOficial/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "los40",
            name = "LOS40",
            subtitle = "Éxitos musicales en directo · PRISA",
            streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/LOS40.mp3",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFF8E24AA,
            badgeShort = "L40",
            logoUrl = "https://graph.facebook.com/los40/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "los40_classic",
            name = "LOS40 Classic",
            subtitle = "Grandes éxitos de los 80 y 90 · PRISA",
            streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/LOS40_CLASSIC.mp3",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFF512DA8,
            badgeShort = "40CL",
            logoUrl = "https://graph.facebook.com/Los40Classic.Oficial/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "los40_dance",
            name = "LOS40 Dance",
            subtitle = "Electrónica y sesiones DJ · PRISA",
            streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/LOS40_DANCE.mp3",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFF00897B,
            badgeShort = "40DN",
            logoUrl = "https://graph.facebook.com/los40dance/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "los40_urban",
            name = "LOS40 Urban",
            subtitle = "Reguetón, trap y urbano · PRISA",
            streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/LOS40_URBAN.mp3",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFFD84315,
            badgeShort = "40UR",
            logoUrl = "https://graph.facebook.com/los40urban/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "megastar_fm",
            name = "MegaStar FM",
            subtitle = "Solo temazos · Ábside Media",
            streamUrl = "https://megastar-cope.flumotion.com/playlist.m3u8",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFFEF6C00,
            badgeShort = "MEGA",
            logoUrl = "https://graph.facebook.com/MegaStarFM/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "rac_105",
            name = "RAC 105",
            subtitle = "Música y entretenimiento · Grupo Godó",
            streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/RAC105.mp3",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFF0288D1,
            badgeShort = "R105",
            logoUrl = "https://graph.facebook.com/rac105/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "radiole",
            name = "Radiolé",
            subtitle = "Flamenco, copla y música española · PRISA",
            streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/RADIOLE.mp3",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFFC62828,
            badgeShort = "OLÉ",
            logoUrl = "https://graph.facebook.com/radiole/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "rne_3",
            name = "RNE Radio 3",
            subtitle = "Música alternativa e indie · RTVE",
            streamUrl = "https://rtvelivestream.rtve.es/rtvesec/rne/rne_r3_main.m3u8",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFF2E6A60,
            badgeShort = "R3",
            logoUrl = "https://graph.facebook.com/radio3/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "rock_fm",
            name = "Rock FM",
            subtitle = "Clásicos del rock 24h · Ábside Media",
            streamUrl = "https://rockfm-cope.flumotion.com/playlist.m3u8",
            channelType = ChannelType.RADIO,
            category = "Música",
            accentColorHex = 0xFF424242,
            badgeShort = "ROCK",
            logoUrl = "https://graph.facebook.com/RockFM/picture?width=200&height=200"
        ),

        // Deportes
        MediaChannel(
            id = "radio_marca",
            name = "Radio Marca",
            subtitle = "Deporte en directo las 24 horas",
            streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/RADIOMARCA_NACIONAL.mp3",
            channelType = ChannelType.RADIO,
            category = "Deportes",
            accentColorHex = 0xFFD32F2F,
            badgeShort = "MRC",
            logoUrl = "https://graph.facebook.com/RadioMARCA/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "real_betis_radio",
            name = "Real Betis Radio",
            subtitle = "Actualidad y partidos · RBB",
            streamUrl = "https://comcast01-h-cloud.flumotion.com/betistv/radio1.mp3",
            channelType = ChannelType.RADIO,
            category = "Deportes",
            accentColorHex = 0xFF00954C,
            badgeShort = "RBB",
            logoUrl = "https://graph.facebook.com/realbetisbalompie/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "sevilla_fc_radio",
            name = "Sevilla FC Radio",
            subtitle = "Actualidad deportiva · SFC",
            streamUrl = "https://livesg.sevillafc.hiway.media/restreamer/sevillafc_client/gpu-f-c1-7/restreamer/outgest/77e28a19-40d0-4940-8524-d2fab3d287e6/audio_manifest.m3u8",
            channelType = ChannelType.RADIO,
            category = "Deportes",
            accentColorHex = 0xFFB71C1C,
            badgeShort = "SFC",
            logoUrl = "https://graph.facebook.com/sevillafc/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "valencia_cf_radio",
            name = "Valencia CF Radio",
            subtitle = "Deporte y directos · VCF",
            streamUrl = "https://radio-valencia-direct.flumotion.com/rvfc/shoutcast.mp3",
            channelType = ChannelType.RADIO,
            category = "Deportes",
            accentColorHex = 0xFFEF6C00,
            badgeShort = "VCF",
            logoUrl = "https://graph.facebook.com/ValenciaCF/picture?width=200&height=200"
        ),

        // Cultura y clásica
        MediaChannel(
            id = "catalunya_musica",
            name = "Catalunya Música",
            subtitle = "Música clásica y jazz · 3Cat",
            streamUrl = "https://directes-radio-int.3catdirectes.cat/live-content/catalunya-musica-hls/master.m3u8",
            channelType = ChannelType.RADIO,
            category = "Cultura",
            accentColorHex = 0xFF3949AB,
            badgeShort = "CMUS",
            logoUrl = "https://www.radio.de/300/catalunyamusica.png?version=62af98d08d7e7541f2cad9abc4c6edc2"
        ),
        MediaChannel(
            id = "rne_clasica",
            name = "Radio Clásica RNE",
            subtitle = "Clásica, jazz y conciertos · RTVE",
            streamUrl = "https://rtvelivestream.rtve.es/rtvesec/rne/rne_r2_main.m3u8",
            channelType = ChannelType.RADIO,
            category = "Cultura",
            accentColorHex = 0xFF365573,
            badgeShort = "RC",
            logoUrl = "https://graph.facebook.com/radioclasicartve/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "radio_galega_musica",
            name = "Radio Galega Música",
            subtitle = "Cultura y música gallega · CRTVG",
            streamUrl = "https://crtvg-radiogalega-musica-hls.flumotion.cloud/playlist.m3u8",
            channelType = ChannelType.RADIO,
            category = "Cultura",
            accentColorHex = 0xFF00838F,
            badgeShort = "RGM",
            logoUrl = "https://graph.facebook.com/RadioGalegaMusica/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "radio_maria",
            name = "Radio María",
            subtitle = "Cultura, valores y acompañamiento",
            streamUrl = "https://dreamsiteradiocp2.com/proxy/rmspain1?mp=/stream",
            channelType = ChannelType.RADIO,
            category = "Cultura",
            accentColorHex = 0xFF1565C0,
            badgeShort = "RM",
            logoUrl = "https://graph.facebook.com/RadioMariaSpa/picture?width=200&height=200"
        ),

        // Autonómicas
        MediaChannel(
            id = "a_punt_radio",
            name = "À Punt Ràdio",
            subtitle = "Comunitat Valenciana",
            streamUrl = "https://fastly.live.brightcove.com/1854461588069069227/eu-central-1/6057955885001/eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJob3N0IjoiZWFxNWh4LmVncmVzcy53YzQ3bTEiLCJhY2NvdW50X2lkIjoiNjA1Nzk1NTg4NTAwMSIsImVobiI6ImZhc3RseS5saXZlLmJyaWdodGNvdmUuY29tIiwiaXNzIjoiYmxpdmUtcGxheWJhY2stc291cmNlLWFwaSIsInN1YiI6InBhdGhtYXB0b2tlbiIsImF1ZCI6WyI2MDU3OTU1ODg1MDAxIl0sImp0aSI6IjE4NTQ0NjE1ODgwNjkwNjkyMjcifQ.RKqA-z0MRntFVph2G3tE9YzBp7vfdMXcynOKpyqvZTg/playlist-hls-dvr.m3u8",
            channelType = ChannelType.RADIO,
            category = "Autonómicas",
            accentColorHex = 0xFF283593,
            badgeShort = "ÀP",
            logoUrl = "https://graph.facebook.com/APuntRadio/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "aragon_radio",
            name = "Aragón Radio",
            subtitle = "Actualidad de Aragón · CARTV",
            streamUrl = "https://eu.mdstrm.com/audio/69934495897db8e420c636a4/live.m3u8",
            channelType = ChannelType.RADIO,
            category = "Autonómicas",
            accentColorHex = 0xFFC62828,
            badgeShort = "ARAG",
            logoUrl = "https://graph.facebook.com/aragonradio/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "canal_extremadura_radio",
            name = "Canal Extremadura Radio",
            subtitle = "Actualidad de Extremadura",
            streamUrl = "https://dpdcrurkn82q1.cloudfront.net/wct-24e14bfa-c6bf-4b58-9b12-dda97484f818/continuous/4d975a39-0232-43e0-9277-9503453777a9/radio-live/index.m3u8",
            channelType = ChannelType.RADIO,
            category = "Autonómicas",
            accentColorHex = 0xFF2E7D32,
            badgeShort = "CEX",
            logoUrl = "https://graph.facebook.com/CanalExtremadura/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "canal_sur_radio",
            name = "Canal Sur Radio",
            subtitle = "Actualidad de Andalucía · RTVA",
            streamUrl = "https://rtva-live-radio.flumotion.com/rtva/csr.mp3",
            channelType = ChannelType.RADIO,
            category = "Autonómicas",
            accentColorHex = 0xFF00695C,
            badgeShort = "CSR",
            logoUrl = "https://graph.facebook.com/CanalSurRadioAndalucia/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "canarias_radio",
            name = "Canarias Radio",
            subtitle = "Información de las Islas Canarias · RTVC",
            streamUrl = "https://rtvc-radio.flumotion.com/rtvc-radio/radio1-high.mp3",
            channelType = ChannelType.RADIO,
            category = "Autonómicas",
            accentColorHex = 0xFF0277BD,
            badgeShort = "CR",
            logoUrl = "https://graph.facebook.com/LaRadioCanaria/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "catalunya_radio",
            name = "Catalunya Ràdio",
            subtitle = "Actualidad de Cataluña · 3Cat",
            streamUrl = "https://directes-radio-int.3catdirectes.cat/live-content/catalunya-radio-hls/master.m3u8",
            channelType = ChannelType.RADIO,
            category = "Autonómicas",
            accentColorHex = 0xFFD84315,
            badgeShort = "CATR",
            logoUrl = "https://graph.facebook.com/catradio/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "cmm_radio",
            name = "CMM Radio",
            subtitle = "Castilla-La Mancha Media",
            streamUrl = "https://cdnapisec.kaltura.com/p/2288691/sp/228869100/playManifest/entryId/1_fmx3e3sd/protocol/https/format/applehttp/a.m3u8",
            channelType = ChannelType.RADIO,
            category = "Autonómicas",
            accentColorHex = 0xFF6A1B9A,
            badgeShort = "CMM",
            logoUrl = "https://graph.facebook.com/CMMediaes/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "euskadi_irratia",
            name = "Euskadi Irratia",
            subtitle = "Actualidad en euskera · EITB",
            streamUrl = "https://multimedia.eitb.eus/live-content/euskadirratia-hls/master.m3u8",
            channelType = ChannelType.RADIO,
            category = "Autonómicas",
            accentColorHex = 0xFF00796B,
            badgeShort = "EI",
            logoUrl = "https://graph.facebook.com/Euskadi.Irratia/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "ib3_radio",
            name = "IB3 Ràdio",
            subtitle = "Illes Balears",
            streamUrl = "https://icecast.ib3radio.com/ib3radio.mp3",
            channelType = ChannelType.RADIO,
            category = "Autonómicas",
            accentColorHex = 0xFF00838F,
            badgeShort = "IB3",
            logoUrl = "https://graph.facebook.com/IB3org/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "onda_madrid",
            name = "Onda Madrid",
            subtitle = "Comunidad de Madrid · Telemadrid",
            streamUrl = "https://live.telemadrid.cross-media.es/6389769037112/eu-central-1/6416060453001/eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJob3N0IjoiajI5YjgyLmVncmVzcy5haGc3NmwiLCJhY2NvdW50X2lkIjoiNjQxNjA2MDQ1MzAwMSIsImVobiI6ImxpdmUudGVsZW1hZHJpZC5jcm9zcy1tZWRpYS5lcyIsImlzcyI6ImJsaXZlLXBsYXliYWNrLXNvdXJjZS1hcGkiLCJzdWIiOiJwYXRobWFwdG9rZW4iLCJhdWQiOlsiNjQxNjA2MDQ1MzAwMSJdLCJqdGkiOiI2Mzg5NzY5MDM3MTEyIn0.mSEPQICNIKBAWWzolDpDk6cERGe7k93rkqQunSc6cG4/playlist-hls-dvr.m3u8",
            channelType = ChannelType.RADIO,
            category = "Autonómicas",
            accentColorHex = 0xFFC2185B,
            badgeShort = "OM",
            logoUrl = "https://graph.facebook.com/ondamadridradio/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "rac1",
            name = "RAC1",
            subtitle = "Generalista y deporte · Cataluña",
            streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/RAC_1.mp3",
            channelType = ChannelType.RADIO,
            category = "Autonómicas",
            accentColorHex = 0xFF1A237E,
            badgeShort = "RAC1",
            logoUrl = "https://graph.facebook.com/rac1oficial/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "radio_euskadi",
            name = "Radio Euskadi",
            subtitle = "Actualidad del País Vasco · EITB",
            streamUrl = "https://multimedia.eitb.eus/live-content/radioeuskadi-hls/master.m3u8",
            channelType = ChannelType.RADIO,
            category = "Autonómicas",
            accentColorHex = 0xFF00695C,
            badgeShort = "RE",
            logoUrl = "https://graph.facebook.com/radioeuskadi.RE/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "radio_galega",
            name = "Radio Galega",
            subtitle = "Actualidad de Galicia · CRTVG",
            streamUrl = "https://crtvg-radiogalega-hls.flumotion.cloud/playlist.m3u8",
            channelType = ChannelType.RADIO,
            category = "Autonómicas",
            accentColorHex = 0xFF0277BD,
            badgeShort = "RG",
            logoUrl = "https://graph.facebook.com/aradiogalega/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "rpa_asturias",
            name = "RPA Asturias",
            subtitle = "Principado de Asturias · RTPA",
            streamUrl = "https://cdn-rtpa.watchity.net/wct-3545e416-1a16-44b5-b0db-481136ecacc9/continuous/7be5c015-1da2-4927-a49b-8d232faa69be/radio/index.m3u8",
            channelType = ChannelType.RADIO,
            category = "Autonómicas",
            accentColorHex = 0xFF1976D2,
            badgeShort = "RPA",
            logoUrl = "https://graph.facebook.com/RTPAoficial/picture?width=200&height=200"
        )
    )

    val fallbackTvChannels: List<MediaChannel> = listOf(
        // Generalistas
        MediaChannel(
            id = "rtve_la1",
            name = "La 1 (RTVE)",
            subtitle = "Generalista nacional · RTVE",
            streamUrl = "https://stream.ads.ottera.tv/playlist.m3u8?network_id=15619",
            channelType = ChannelType.TV,
            category = "Generalistas",
            accentColorHex = 0xFF1B56A8,
            badgeShort = "La1",
            logoUrl = "https://graph.facebook.com/la1detve/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "rtve_la2",
            name = "La 2 (RTVE)",
            subtitle = "Cultura, ciencia y documentales · RTVE",
            streamUrl = "https://stream.ads.ottera.tv/playlist.m3u8?network_id=15618",
            channelType = ChannelType.TV,
            category = "Generalistas",
            accentColorHex = 0xFF00877D,
            badgeShort = "La2",
            logoUrl = "https://graph.facebook.com/la2detve/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "bom_cine",
            name = "BOM Cine",
            subtitle = "Cine en abierto 24h",
            streamUrl = "https://squirrel.cdn.plenitas.pro/bomcine/hls/master.m3u8",
            channelType = ChannelType.TV,
            category = "Generalistas",
            accentColorHex = 0xFFD84315,
            badgeShort = "BOM",
            logoUrl = "https://pbs.twimg.com/profile_images/2132459019826601984/PFGgrKY6_200x200.png"
        ),
        MediaChannel(
            id = "el_toro_tv",
            name = "El Toro TV",
            subtitle = "Actualidad y debate en abierto",
            streamUrl = "https://streaming-1.eltorotv.com/lb0/eltorotv-streaming-web/index.m3u8",
            channelType = ChannelType.TV,
            category = "Generalistas",
            accentColorHex = 0xFFB71C1C,
            badgeShort = "TORO",
            logoUrl = "https://graph.facebook.com/eltorotv.es/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "rne_accesible_tv",
            name = "RNE Accesible TV",
            subtitle = "RNE en directo accesible · RTVE",
            streamUrl = "https://ztnr.rtve.es/ztnr/6688753.m3u8",
            channelType = ChannelType.TV,
            category = "Generalistas",
            accentColorHex = 0xFFD9531E,
            badgeShort = "RNE",
            logoUrl = "https://graph.facebook.com/radionacionalrne/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "squirrel",
            name = "Squirrel",
            subtitle = "Cine y entretenimiento en abierto",
            streamUrl = "https://squirrel.cdn.plenitas.pro/squirrel-es/hls/master.m3u8",
            channelType = ChannelType.TV,
            category = "Generalistas",
            accentColorHex = 0xFF6A1B9A,
            badgeShort = "SQRL",
            logoUrl = "https://pbs.twimg.com/profile_images/1868605710218514432/98bLWAHa_200x200.jpg"
        ),
        MediaChannel(
            id = "squirrel_2",
            name = "Squirrel 2",
            subtitle = "Entretenimiento y cine · TDT",
            streamUrl = "https://squirrel.cdn.plenitas.pro/squirreldos/hls/master.m3u8",
            channelType = ChannelType.TV,
            category = "Generalistas",
            accentColorHex = 0xFF8E24AA,
            badgeShort = "SQ2",
            logoUrl = "https://pbs.twimg.com/profile_images/2007038154994294784/NqJe7hvI_200x200.jpg"
        ),
        MediaChannel(
            id = "trece",
            name = "TRECE",
            subtitle = "Actualidad, cine y debate · Ábside Media",
            streamUrl = "https://play.cdn.enetres.net/091DB7AFBD77442B9BA2F141DCC182F5021/021/playlist.m3u8",
            channelType = ChannelType.TV,
            category = "Generalistas",
            accentColorHex = 0xFF00695C,
            badgeShort = "13",
            logoUrl = "https://graph.facebook.com/TRECEtves/picture?width=200&height=200"
        ),

        // Informativos
        MediaChannel(
            id = "rtve_24h",
            name = "RTVE 24 horas",
            subtitle = "Informativo continuo en abierto",
            streamUrl = "https://ztnr.rtve.es/ztnr/1694255.m3u8",
            channelType = ChannelType.TV,
            category = "Informativos",
            accentColorHex = 0xFFB84A39,
            badgeShort = "24h",
            logoUrl = "https://pbs.twimg.com/profile_images/1634293543987453954/mb1Rzmso_200x200.jpg"
        ),
        MediaChannel(
            id = "canal_sur_noticias",
            name = "Canal Sur Más Noticias",
            subtitle = "Actualidad continua · RTVA",
            streamUrl = "https://rtva-channel42.flumotion.cloud/playlist.m3u8",
            channelType = ChannelType.TV,
            category = "Informativos",
            accentColorHex = 0xFF00796B,
            badgeShort = "CSMN",
            logoUrl = "https://graph.facebook.com/CanalSurNoticias/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "el_confidencial_tv",
            name = "El Confidencial TV",
            subtitle = "Actualidad económica y política",
            streamUrl = "https://sis-global.prod.samsungtv.plus/v1/tvpprd/sc-bmo0niz694whx.m3u8",
            channelType = ChannelType.TV,
            category = "Informativos",
            accentColorHex = 0xFF1A237E,
            badgeShort = "EC",
            logoUrl = "https://graph.facebook.com/elconfidencial/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "el_pais_tv",
            name = "El País TV",
            subtitle = "Directos y análisis editorial",
            streamUrl = "https://d2epgk1fomaa1g.cloudfront.net/v1/master/3722c60a815c199d9c0ef36c5b73da68a62b09d1/cc-9n8y4tw0bk3an/live/fast-channel-el-pais/fast-channel-el-pais.m3u8",
            channelType = ChannelType.TV,
            category = "Informativos",
            accentColorHex = 0xFF1B4E8A,
            badgeShort = "EP",
            logoUrl = "https://graph.facebook.com/elpais/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "euronews_es",
            name = "Euronews Español",
            subtitle = "Noticias europeas e internacionales",
            streamUrl = "https://69c8e7fb.wurl.com/master/f36d25e7e52f1ba8d7e56eb859c636563214f541/WGlhb21pLWV1X0V1cm9uZXdzU3BhbmlzaF9ITFM/playlist.m3u8",
            channelType = ChannelType.TV,
            category = "Informativos",
            accentColorHex = 0xFF0288D1,
            badgeShort = "EURO",
            logoUrl = "https://graph.facebook.com/es.euronews/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "exn24",
            name = "EXN24 Extremadura Noticias",
            subtitle = "Noticias 24h · Canal Extremadura",
            streamUrl = "https://dsdhx5k1zli7y.cloudfront.net/wct-73d928aa-5bc9-408c-97c6-61d898009440/continuous/41fa7b5f-29f3-4b34-8dee-a68fa27a7080/index.m3u8",
            channelType = ChannelType.TV,
            category = "Informativos",
            accentColorHex = 0xFF2E7D32,
            badgeShort = "EX24",
            logoUrl = "https://graph.facebook.com/noticiasCEX/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "negocios_tv",
            name = "Negocios TV",
            subtitle = "Economía, mercados y geopolítica",
            streamUrl = "https://negociostv-negociostv-samsunges.amagi.tv/hls/amagi_hls_data_negociost-negociostv-samsunges/CDN/playlist.m3u8",
            channelType = ChannelType.TV,
            category = "Informativos",
            accentColorHex = 0xFF004D40,
            badgeShort = "NEG",
            logoUrl = "https://graph.facebook.com/Negociostele/picture?width=200&height=200"
        ),

        // Deportes
        MediaChannel(
            id = "rtve_tdp",
            name = "Teledeporte",
            subtitle = "Deportes en directo · RTVE",
            streamUrl = "https://stream.ads.ottera.tv/playlist.m3u8?network_id=15601",
            channelType = ChannelType.TV,
            category = "Deportes",
            accentColorHex = 0xFFE67E22,
            badgeShort = "TDP",
            logoUrl = "https://graph.facebook.com/teledeporteRTVE/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "real_madrid_tv",
            name = "Real Madrid TV",
            subtitle = "Emisión oficial internacional (inglés)",
            streamUrl = "https://rmtv.akamaized.net/hls/live/2043154/rmtv-en-web/master.m3u8",
            channelType = ChannelType.TV,
            category = "Deportes",
            accentColorHex = 0xFF283593,
            badgeShort = "RMTV",
            logoUrl = "https://graph.facebook.com/RealMadrid/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "top_barca",
            name = "Top Barça",
            subtitle = "Canal oficial FC Barcelona en español",
            streamUrl = "https://amg17560-fcb-amg17560c2-samsung-es-9803.playouts.now.amagi.tv/ts-eu-w1-n2/playlist/amg17560-fcbarcelona-topbarcaspanish-samsunges/playlist.m3u8",
            channelType = ChannelType.TV,
            category = "Deportes",
            accentColorHex = 0xFFA50044,
            badgeShort = "FCB",
            logoUrl = "https://graph.facebook.com/fcbarcelona/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "futsalmafer",
            name = "Futsalmafer.tv",
            subtitle = "Fútbol sala en directo",
            streamUrl = "https://play.agenciastreaming.com:8081/futsalmafertv/index.m3u8",
            channelType = ChannelType.TV,
            category = "Deportes",
            accentColorHex = 0xFFEF6C00,
            badgeShort = "FSAL",
            logoUrl = "https://graph.facebook.com/futsalmafer.tv/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "horse_tv",
            name = "Horse TV",
            subtitle = "Hípica y competiciones ecuestres",
            streamUrl = "https://squirrel.cdn.plenitas.pro/hprse-es/hls/master.m3u8",
            channelType = ChannelType.TV,
            category = "Deportes",
            accentColorHex = 0xFF5D4037,
            badgeShort = "HRSE",
            logoUrl = "https://graph.facebook.com/horsetvES/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "nautical_channel",
            name = "Nautical Channel",
            subtitle = "Deportes náuticos y vela",
            streamUrl = "https://squirrel.cdn.plenitas.pro/nautical-es/hls/master.m3u8",
            channelType = ChannelType.TV,
            category = "Deportes",
            accentColorHex = 0xFF0277BD,
            badgeShort = "NAUT",
            logoUrl = "https://graph.facebook.com/nauticalchannelesp/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "vinx_tv",
            name = "Vinx TV",
            subtitle = "Deporte regional y polideportivo",
            streamUrl = "https://live.enfoque.media:5443/live/streams/vinxtv.m3u8",
            channelType = ChannelType.TV,
            category = "Deportes",
            accentColorHex = 0xFFD81B60,
            badgeShort = "VINX",
            logoUrl = "https://graph.facebook.com/VinxTV/picture?width=200&height=200"
        ),

        // Infantil
        MediaChannel(
            id = "rtve_clan",
            name = "Clan TV",
            subtitle = "Infantil y juvenil · RTVE",
            streamUrl = "https://stream.ads.ottera.tv/playlist.m3u8?network_id=15620",
            channelType = ChannelType.TV,
            category = "Infantil",
            accentColorHex = 0xFF8E44AD,
            badgeShort = "CLAN",
            logoUrl = "https://graph.facebook.com/clantve/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "infantil_extremadura",
            name = "Infantil (Extremadura)",
            subtitle = "Programación infantil · Canal Extremadura",
            streamUrl = "https://cdn-canalextremadura.watchity.net/fast2/master.m3u8",
            channelType = ChannelType.TV,
            category = "Infantil",
            accentColorHex = 0xFF43A047,
            badgeShort = "INF",
            logoUrl = "https://graph.facebook.com/CanalExtremadura/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "pequeradio_tv",
            name = "Pequeradio TV",
            subtitle = "Música y dibujos para peques",
            streamUrl = "https://vps-9f1e2662.vps.ovh.net/hls/antenitatv.m3u8",
            channelType = ChannelType.TV,
            category = "Infantil",
            accentColorHex = 0xFFF57C00,
            badgeShort = "PEQ",
            logoUrl = "https://graph.facebook.com/Pequeradio/picture?width=200&height=200"
        ),

        // Autonómicas
        MediaChannel(
            id = "tv_7tv_andalucia",
            name = "7TV Andalucía",
            subtitle = "Actualidad regional · Andalucía",
            streamUrl = "https://especial7tv.gestec-video.com/hls/regional.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF00695C,
            badgeShort = "7TV",
            logoUrl = "https://graph.facebook.com/7TelevisionAndalucia/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "tv_a_punt",
            name = "À Punt",
            subtitle = "Comunitat Valenciana",
            streamUrl = "https://fastly.live.brightcove.com/1846756479408303045/eu-central-1/6057955885001/eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJob3N0IjoiZWFxNWh4LmVncmVzcy53YzQ3bTEiLCJhY2NvdW50X2lkIjoiNjA1Nzk1NTg4NTAwMSIsImVobiI6ImZhc3RseS5saXZlLmJyaWdodGNvdmUuY29tIiwiaXNzIjoiYmxpdmUtcGxheWJhY2stc291cmNlLWFwaSIsInN1YiI6InBhdGhtYXB0b2tlbiIsImF1ZCI6WyI2MDU3OTU1ODg1MDAxIl0sImp0aSI6IjE4NDY3NTY0Nzk0MDgzMDMwNDUifQ.o6wb_VA-TVxl3ERgr7FKLlaTjY7smErmsf73QAydySE/playlist-hls-dvr.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF283593,
            badgeShort = "ÀP",
            logoUrl = "https://graph.facebook.com/apuntmedia/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "canal_33_madrid",
            name = "Canal 33 Madrid",
            subtitle = "Actualidad local · Comunidad de Madrid",
            streamUrl = "https://media2.streambrothers.com:1936/8140/8140/playlist.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFFC2185B,
            badgeShort = "C33",
            logoUrl = "https://yt3.googleusercontent.com/nMLOOCMI7LojDKtlKoYXJEmVin-_lbR4Y-TgAdQ7RvJvuinOI109sFGIl_HwbqlWn3g7qMDH=s200"
        ),
        MediaChannel(
            id = "canal_4_mallorca",
            name = "Canal 4 TV Mallorca",
            subtitle = "Actualidad de Illes Balears",
            streamUrl = "https://5caf24a595d94.streamlock.net:1937/8110/8110/playlist.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF00838F,
            badgeShort = "C4",
            logoUrl = "https://graph.facebook.com/GRUP4COM/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "canal_extremadura_tv",
            name = "Canal Extremadura",
            subtitle = "Televisión autonómica de Extremadura",
            streamUrl = "https://d2ymuyhevki1a1.cloudfront.net/wct-ddd2992e-86fc-4611-a491-7f392259e9ba/continuous/9be76611-d2cd-474d-bf19-ef702ba31b02/index.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF2E7D32,
            badgeShort = "CEX",
            logoUrl = "https://graph.facebook.com/CanalExtremadura/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "canal_sur_2",
            name = "Canal Sur 2 Accesible",
            subtitle = "Señal accesible · RTVA Andalucía",
            streamUrl = "https://rtva-channel22.flumotion.cloud/playlist.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF00897B,
            badgeShort = "CS2",
            logoUrl = "https://graph.facebook.com/canalsurradioytv/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "canal_sur_andalucia",
            name = "Canal Sur Andalucía",
            subtitle = "Televisión autonómica · RTVA",
            streamUrl = "https://live-24-canalsur.interactvty.pro/9bb0f4edcb8946e79f5017ddca6c02b0/74cdbd1b401a7598ab8f3e9b5652c9909daa60dd4f6f96f28396a3f1cfd926f2.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF00695C,
            badgeShort = "CSA",
            logoUrl = "https://graph.facebook.com/canalsurradioytv/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "dejate_historias_tv",
            name = "Déjate de Historias TV",
            subtitle = "Debate y actualidad · Madrid",
            streamUrl = "https://limited44.todostreaming.es/live/dejatedeh-livestream.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF6D4C41,
            badgeShort = "DDH",
            logoUrl = "https://graph.facebook.com/DejateDeHistoriasTV/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "distrito_tv",
            name = "Distrito TV",
            subtitle = "Actualidad y entretenimiento · Madrid",
            streamUrl = "https://live.emitstream.com/hls/3mn7wpcv7hbmxmdzaxap/master.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF455A64,
            badgeShort = "DIST",
            logoUrl = "https://graph.facebook.com/2004860103163343/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "etb_1",
            name = "ETB 1",
            subtitle = "Televisión pública en euskera · EITB",
            streamUrl = "https://cdn1.etbon.eus/etb1/index.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF00796B,
            badgeShort = "ETB1",
            logoUrl = "https://graph.facebook.com/eitb/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "etb_2",
            name = "ETB 2",
            subtitle = "Actualidad del País Vasco · EITB",
            streamUrl = "https://cdn1.etbon.eus/etb2/index.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF004D40,
            badgeShort = "ETB2",
            logoUrl = "https://graph.facebook.com/eitb/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "popular_tv_cantabria",
            name = "Popular TV Cantabria",
            subtitle = "Actualidad regional · Cantabria",
            streamUrl = "https://limited12.todostreaming.es/live/ptvcantabria-livestream.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF3949AB,
            badgeShort = "PTVC",
            logoUrl = "https://graph.facebook.com/populartvcantabria/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "popular_tv_murcia",
            name = "Popular TV Murcia",
            subtitle = "Actualidad regional · Región de Murcia",
            streamUrl = "https://stream-us-east-1.getpublica.com/playlist.m3u8?network_id=12690&live=1",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF1E88E5,
            badgeShort = "PTVM",
            logoUrl = "https://pbs.twimg.com/profile_images/2116849690226380800/JoFN9Vgz_200x200.jpg"
        ),
        MediaChannel(
            id = "tv_canaria",
            name = "TV Canaria (RTVC)",
            subtitle = "Televisión autonómica · Islas Canarias",
            streamUrl = "https://d1oyt3v08gcy18.cloudfront.net/index-events.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF0277BD,
            badgeShort = "RTVC",
            logoUrl = "https://graph.facebook.com/RadioTelevisionCanaria/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "tv_rioja",
            name = "TV Rioja",
            subtitle = "Actualidad de La Rioja",
            streamUrl = "https://5924d3ad0efcf.streamlock.net/riojatv/riojatvlive/playlist.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFFC62828,
            badgeShort = "TVR",
            logoUrl = "https://pbs.twimg.com/profile_images/1777371033835569152/vuHm8KUZ_200x200.jpg"
        ),
        MediaChannel(
            id = "tv3_cat",
            name = "TV3",
            subtitle = "Televisión pública de Cataluña · 3Cat",
            streamUrl = "https://directes-tv-int-dev.3catdirectes.cat/live-content/tv3-uhd-cmaf/master.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFFD84315,
            badgeShort = "TV3",
            logoUrl = "https://pbs.twimg.com/profile_images/1269286508625891328/rVes9BS__200x200.png"
        ),
        MediaChannel(
            id = "tvg_1",
            name = "TVG",
            subtitle = "Televisión pública de Galicia · CRTVG",
            streamUrl = "https://crtvg-europa.flumotion.cloud/playlist_dvr.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF0277BD,
            badgeShort = "TVG",
            logoUrl = "https://graph.facebook.com/CRTVG/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "tvg_2",
            name = "TVG 2",
            subtitle = "Cultura y deporte de Galicia · CRTVG",
            streamUrl = "https://crtvg-tvg2.flumotion.cloud/playlist_dvr.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF00838F,
            badgeShort = "TVG2",
            logoUrl = "https://graph.facebook.com/CRTVG/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "telemadrid_hd",
            name = "Telemadrid",
            subtitle = "Televisión autonómica · Comunidad de Madrid",
            streamUrl = "https://live.telemadrid.cross-media.es/6389770581112/eu-central-1/6416060453001/eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJob3N0IjoiajI5YjgyLmVncmVzcy5haGc3NmwiLCJhY2NvdW50X2lkIjoiNjQxNjA2MDQ1MzAwMSIsImVobiI6ImxpdmUudGVsZW1hZHJpZC5jcm9zcy1tZWRpYS5lcyIsImlzcyI6ImJsaXZlLXBsYXliYWNrLXNvdXJjZS1hcGkiLCJzdWIiOiJwYXRobWFwdG9rZW4iLCJhdWQiOlsiNjQxNjA2MDQ1MzAwMSJdLCJqdGkiOiI2Mzg5NzcwNTgxMTEyIn0.kqriAMUkHT6m0V6wkCHJum_EUyL4PAi1zJMKlfmYHEU/playlist-hls.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF0077C8,
            badgeShort = "TM",
            logoUrl = "https://graph.facebook.com/telemadrid/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "cat_3catinfo",
            name = "3CatInfo",
            subtitle = "Informativo 24h en catalán · 3Cat",
            streamUrl = "https://directes-tv-int.3catdirectes.cat/live-content/canal324-hls/master.m3u8",
            channelType = ChannelType.TV,
            category = "Informativos",
            accentColorHex = 0xFF1A237E,
            badgeShort = "3CI",
            logoUrl = "https://graph.facebook.com/3catinfo/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "la_8_mediterraneo",
            name = "La 8 Mediterráneo",
            subtitle = "Actualidad · Comunitat Valenciana",
            streamUrl = "https://newscript.gestec-video.com/hls/8TVEVENTOS.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF0288D1,
            badgeShort = "L8M",
            logoUrl = "https://graph.facebook.com/la8mediterraneo/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "tenerife_mas_tv",
            name = "Tenerife Más TV",
            subtitle = "Actualidad local · Islas Canarias",
            streamUrl = "https://k20.usastreams.com:8081/tenerifeplus/index.m3u8",
            channelType = ChannelType.TV,
            category = "Autonómicas",
            accentColorHex = 0xFF00838F,
            badgeShort = "TF+",
            logoUrl = "https://graph.facebook.com/tenerifemastv/picture?width=200&height=200"
        ),
        // RTVE Play canales temáticos en abierto
        MediaChannel(
            id = "rtve_somos_cine",
            name = "Somos Cine (RTVE)",
            subtitle = "Cine español 24h · RTVE Play",
            streamUrl = "https://rtvelivestream.rtve.es/eventual/gofast/playm6_main.m3u8",
            channelType = ChannelType.TV,
            category = "Entretenimiento",
            accentColorHex = 0xFF3949AB,
            badgeShort = "CINE",
            logoUrl = "https://graph.facebook.com/rtveplay/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "rtve_la_revuelta",
            name = "La Revuelta (RTVE)",
            subtitle = "Humor y entrevistas 24h · RTVE Play",
            streamUrl = "https://rtvelivestream.rtve.es/eventual/gofast/playm5_main.m3u8",
            channelType = ChannelType.TV,
            category = "Entretenimiento",
            accentColorHex = 0xFFD84315,
            badgeShort = "REV",
            logoUrl = "https://graph.facebook.com/rtveplay/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "rtve_cocina",
            name = "Cocina (RTVE)",
            subtitle = "Recetas y gastronomía 24h · RTVE Play",
            streamUrl = "https://rtvelivestream.rtve.es/eventual/gofast/playm20_main.m3u8",
            channelType = ChannelType.TV,
            category = "Entretenimiento",
            accentColorHex = 0xFF2E7D32,
            badgeShort = "COC",
            logoUrl = "https://graph.facebook.com/rtveplay/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "rtve_cuentame",
            name = "Cuéntame (RTVE)",
            subtitle = "Maratón de la serie · RTVE Play",
            streamUrl = "https://rtvelivestream.rtve.es/eventual/gofast/playm7_main.m3u8",
            channelType = ChannelType.TV,
            category = "Entretenimiento",
            accentColorHex = 0xFF6D4C41,
            badgeShort = "CUEN",
            logoUrl = "https://graph.facebook.com/rtveplay/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "rtve_la_promesa",
            name = "La Promesa (RTVE)",
            subtitle = "Maratón de la serie · RTVE Play",
            streamUrl = "https://rtvelivestream.rtve.es/eventual/gofast/playm1_main.m3u8",
            channelType = ChannelType.TV,
            category = "Entretenimiento",
            accentColorHex = 0xFFAD1457,
            badgeShort = "PROM",
            logoUrl = "https://graph.facebook.com/rtveplay/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "rtve_conciertos_r3",
            name = "Conciertos Radio 3",
            subtitle = "Música en directo 24h · RTVE Play",
            streamUrl = "https://rtvelivestream.rtve.es/eventual/gofast/playm11_main.m3u8",
            channelType = ChannelType.TV,
            category = "Entretenimiento",
            accentColorHex = 0xFF2E6A60,
            badgeShort = "CR3",
            logoUrl = "https://graph.facebook.com/radio3/picture?width=200&height=200"
        ),
        MediaChannel(
            id = "rtve_70_anos",
            name = "RTVE 70 años",
            subtitle = "Archivo histórico · RTVE Play",
            streamUrl = "https://rtvelivestream.rtve.es/eventual/gofast/playm28_main_dvr.m3u8",
            channelType = ChannelType.TV,
            category = "Entretenimiento",
            accentColorHex = 0xFF546E7A,
            badgeShort = "70A",
            logoUrl = "https://graph.facebook.com/rtveplay/picture?width=200&height=200"
        ),
        // Cadenas oficiales con sesión local en el dispositivo (Atresplayer / Mediaset Infinity / Web oficial)
        MediaChannel(
            id = "web_antena_3",
            name = "Antena 3",
            subtitle = "Directo oficial Atresplayer · sesión local",
            streamUrl = "https://www.atresplayer.com/directos/antena3/",
            channelType = ChannelType.TV,
            category = "Con sesión",
            accentColorHex = 0xFFFF6F00,
            badgeShort = "A3",
            logoUrl = "https://graph.facebook.com/antena3/picture?width=200&height=200",
            isWebChannel = true,
            webPlatformLabel = "Atresplayer"
        ),
        MediaChannel(
            id = "web_lasexta",
            name = "laSexta",
            subtitle = "Directo oficial Atresplayer · sesión local",
            streamUrl = "https://www.atresplayer.com/directos/lasexta/",
            channelType = ChannelType.TV,
            category = "Con sesión",
            accentColorHex = 0xFF2E7D32,
            badgeShort = "6",
            logoUrl = "https://graph.facebook.com/laSexta/picture?width=200&height=200",
            isWebChannel = true,
            webPlatformLabel = "Atresplayer"
        ),
        MediaChannel(
            id = "web_neox",
            name = "Neox",
            subtitle = "Directo oficial Atresplayer · sesión local",
            streamUrl = "https://www.atresplayer.com/directos/neox/",
            channelType = ChannelType.TV,
            category = "Con sesión",
            accentColorHex = 0xFFFFC107,
            badgeShort = "NEOX",
            logoUrl = "https://graph.facebook.com/Neox/picture?width=200&height=200",
            isWebChannel = true,
            webPlatformLabel = "Atresplayer"
        ),
        MediaChannel(
            id = "web_nova",
            name = "Nova",
            subtitle = "Directo oficial Atresplayer · sesión local",
            streamUrl = "https://www.atresplayer.com/directos/nova/",
            channelType = ChannelType.TV,
            category = "Con sesión",
            accentColorHex = 0xFFC2185B,
            badgeShort = "NOVA",
            logoUrl = "https://graph.facebook.com/novatdt/picture?width=200&height=200",
            isWebChannel = true,
            webPlatformLabel = "Atresplayer"
        ),
        MediaChannel(
            id = "web_mega",
            name = "Mega",
            subtitle = "Directo oficial Atresplayer · sesión local",
            streamUrl = "https://www.atresplayer.com/directos/mega/",
            channelType = ChannelType.TV,
            category = "Con sesión",
            accentColorHex = 0xFF263238,
            badgeShort = "MEGA",
            logoUrl = "https://graph.facebook.com/MegaTDT/picture?width=200&height=200",
            isWebChannel = true,
            webPlatformLabel = "Atresplayer"
        ),
        MediaChannel(
            id = "web_atreseries",
            name = "Atreseries",
            subtitle = "Directo oficial Atresplayer · sesión local",
            streamUrl = "https://www.atresplayer.com/directos/atreseries/",
            channelType = ChannelType.TV,
            category = "Con sesión",
            accentColorHex = 0xFF1E88E5,
            badgeShort = "A3S",
            logoUrl = "https://graph.facebook.com/atreseries/picture?width=200&height=200",
            isWebChannel = true,
            webPlatformLabel = "Atresplayer"
        ),
        MediaChannel(
            id = "web_telecinco",
            name = "Telecinco",
            subtitle = "Directo oficial Mediaset Infinity · sesión local",
            streamUrl = "https://www.mediasetinfinity.es/directo/telecinco/",
            channelType = ChannelType.TV,
            category = "Con sesión",
            accentColorHex = 0xFF0097E6,
            badgeShort = "T5",
            logoUrl = "https://graph.facebook.com/tele5/picture?width=200&height=200",
            isWebChannel = true,
            webPlatformLabel = "Mediaset"
        ),
        MediaChannel(
            id = "web_cuatro",
            name = "Cuatro",
            subtitle = "Directo oficial Mediaset Infinity · sesión local",
            streamUrl = "https://www.mediasetinfinity.es/directo/cuatro/",
            channelType = ChannelType.TV,
            category = "Con sesión",
            accentColorHex = 0xFFD32F2F,
            badgeShort = "4",
            logoUrl = "https://graph.facebook.com/cuatro/picture?width=200&height=200",
            isWebChannel = true,
            webPlatformLabel = "Mediaset"
        ),
        MediaChannel(
            id = "web_fdf",
            name = "FDF",
            subtitle = "Directo oficial Mediaset Infinity · sesión local",
            streamUrl = "https://www.mediasetinfinity.es/directo/fdf/",
            channelType = ChannelType.TV,
            category = "Con sesión",
            accentColorHex = 0xFF00ACC1,
            badgeShort = "FDF",
            logoUrl = "https://graph.facebook.com/factoriadeficcion/picture?width=200&height=200",
            isWebChannel = true,
            webPlatformLabel = "Mediaset"
        ),
        MediaChannel(
            id = "web_energy",
            name = "Energy",
            subtitle = "Directo oficial Mediaset Infinity · sesión local",
            streamUrl = "https://www.mediasetinfinity.es/directo/energy/",
            channelType = ChannelType.TV,
            category = "Con sesión",
            accentColorHex = 0xFF212121,
            badgeShort = "ENRG",
            logoUrl = "https://graph.facebook.com/E.EnergyTV/picture?width=200&height=200",
            isWebChannel = true,
            webPlatformLabel = "Mediaset"
        ),
        MediaChannel(
            id = "web_divinity",
            name = "Divinity",
            subtitle = "Directo oficial Mediaset Infinity · sesión local",
            streamUrl = "https://www.mediasetinfinity.es/directo/divinity/",
            channelType = ChannelType.TV,
            category = "Con sesión",
            accentColorHex = 0xFFE91E63,
            badgeShort = "DIV",
            logoUrl = "https://graph.facebook.com/divinityes/picture?width=200&height=200",
            isWebChannel = true,
            webPlatformLabel = "Mediaset"
        ),
        MediaChannel(
            id = "web_be_mad",
            name = "Be Mad",
            subtitle = "Directo oficial Mediaset Infinity · sesión local",
            streamUrl = "https://www.mediasetinfinity.es/directo/bemad/",
            channelType = ChannelType.TV,
            category = "Con sesión",
            accentColorHex = 0xFF546E7A,
            badgeShort = "BMAD",
            logoUrl = "https://graph.facebook.com/BeMadTV/picture?width=200&height=200",
            isWebChannel = true,
            webPlatformLabel = "Mediaset"
        ),
        MediaChannel(
            id = "web_boing",
            name = "Boing",
            subtitle = "Infantil · Mediaset Infinity · sesión local",
            streamUrl = "https://www.mediasetinfinity.es/directo/boing/",
            channelType = ChannelType.TV,
            category = "Con sesión",
            accentColorHex = 0xFF1E88E5,
            badgeShort = "BOIN",
            logoUrl = "https://graph.facebook.com/boinges/picture?width=200&height=200",
            isWebChannel = true,
            webPlatformLabel = "Mediaset"
        ),
        MediaChannel(
            id = "web_dmax",
            name = "DMAX",
            subtitle = "Documentales y motor · web oficial",
            streamUrl = "https://dmax.marca.com/en-directo",
            channelType = ChannelType.TV,
            category = "Con sesión",
            accentColorHex = 0xFF2E7D32,
            badgeShort = "DMAX",
            logoUrl = "https://graph.facebook.com/DMAXes/picture?width=200&height=200",
            isWebChannel = true,
            webPlatformLabel = "DMAX"
        ),
        MediaChannel(
            id = "web_dkiss",
            name = "DKISS",
            subtitle = "Actualidad y estilo de vida · web oficial",
            streamUrl = "https://www.dkiss.es",
            channelType = ChannelType.TV,
            category = "Con sesión",
            accentColorHex = 0xFFD81B60,
            badgeShort = "DKIS",
            logoUrl = "https://graph.facebook.com/DKissTV/picture?width=200&height=200",
            isWebChannel = true,
            webPlatformLabel = "DKISS"
        ),
        MediaChannel(
            id = "web_ten",
            name = "TEN",
            subtitle = "Series y entretenimiento · web oficial",
            streamUrl = "https://tentv.es",
            channelType = ChannelType.TV,
            category = "Con sesión",
            accentColorHex = 0xFF00838F,
            badgeShort = "TEN",
            logoUrl = "https://graph.facebook.com/televisionten/picture?width=200&height=200",
            isWebChannel = true,
            webPlatformLabel = "TEN"
        ),
        MediaChannel(
            id = "web_aragon_tv",
            name = "Aragón TV",
            subtitle = "Aragón Play oficial · sesión local",
            streamUrl = "https://www.aragonplay.es/watch/live/69934178aea15ae34fa39ad0",
            channelType = ChannelType.TV,
            category = "Con sesión",
            accentColorHex = 0xFFC62828,
            badgeShort = "ATV",
            logoUrl = "https://graph.facebook.com/AragonTV/picture?width=200&height=200",
            isWebChannel = true,
            webPlatformLabel = "Aragón Play"
        )
    )

    val defaultFeedSources: List<FeedSource> = listOf(
        FeedSource(
            id = "xataka",
            name = "Xataka",
            shortBadge = "XTK",
            url = "https://www.xataka.com/feedburner.xml",
            kind = FeedSourceKind.NEWSPAPER,
            category = "Prensa",
            accentColorHex = 0xFF1F9D55
        ),
        FeedSource(
            id = "el_pais",
            name = "El País",
            shortBadge = "EP",
            url = "https://feeds.elpais.com/mrss-s/pages/ep/site/elpais.com/portada",
            kind = FeedSourceKind.NEWSPAPER,
            category = "Prensa",
            accentColorHex = 0xFF1B4E8A
        ),
        FeedSource(
            id = "el_huffpost",
            name = "El HuffPost",
            shortBadge = "HP",
            url = "https://www.huffingtonpost.es/feeds/index.xml",
            kind = FeedSourceKind.NEWSPAPER,
            category = "Prensa",
            accentColorHex = 0xFF0DBE98
        ),
        FeedSource(
            id = "as_diario",
            name = "AS",
            shortBadge = "AS",
            url = "https://feeds.as.com/mrss-s/pages/as/site/as.com/portada",
            kind = FeedSourceKind.NEWSPAPER,
            category = "Prensa",
            accentColorHex = 0xFFC62828
        ),
        FeedSource(
            id = "yt_masmadrid",
            name = "Más Madrid",
            shortBadge = "MM",
            url = "https://www.youtube.com/feeds/videos.xml?channel_id=UCvD0FFB7_jq06jWbkxy8e-g",
            kind = FeedSourceKind.YOUTUBE,
            category = "YouTube",
            accentColorHex = 0xFF11B69B
        ),
        FeedSource(
            id = "yt_esavants",
            name = "eSavants",
            shortBadge = "ES",
            url = "https://www.youtube.com/feeds/videos.xml?channel_id=UCcUr_9FT9kFwSY_iP3Yh8Ig",
            kind = FeedSourceKind.YOUTUBE,
            category = "YouTube",
            accentColorHex = 0xFF3949AB
        ),
        FeedSource(
            id = "yt_alanbarroso",
            name = "Alán Barroso",
            shortBadge = "AB",
            url = "https://www.youtube.com/feeds/videos.xml?channel_id=UC-szrWWIUhm8Imy9s8fWHng",
            kind = FeedSourceKind.YOUTUBE,
            category = "YouTube",
            accentColorHex = 0xFFCC2B24
        ),
        FeedSource(
            id = "yt_topesdegama",
            name = "Topes de Gama",
            shortBadge = "TDG",
            url = "https://www.youtube.com/feeds/videos.xml?channel_id=UCok_yhjwg4WSx3s_2Yh8ZjQ",
            kind = FeedSourceKind.YOUTUBE,
            category = "YouTube",
            accentColorHex = 0xFFEF6C00
        ),
        FeedSource(
            id = "yt_maxmaxdata",
            name = "maxmaxdata",
            shortBadge = "MMD",
            url = "https://www.youtube.com/feeds/videos.xml?channel_id=UC0nvCwGLmrKFZ6phJ19BoYQ",
            kind = FeedSourceKind.YOUTUBE,
            category = "YouTube",
            accentColorHex = 0xFF6A1B9A
        )
    )
}
