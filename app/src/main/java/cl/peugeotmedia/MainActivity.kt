package cl.peugeotmedia
import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val bg = Color.rgb(10,12,16)
    private val panel = Color.rgb(27,31,40)
    private val muted = Color.rgb(165,172,184)
    private val red = Color.rgb(235,25,48)
    private var player: MediaPlayer? = null
    private var status: TextView? = null
    private data class Station(val name:String,val genre:String,val url:String)
    private val stations = listOf(
        Station("Distorsión FM","Rock y metal","https://tunein.radiomaniacos.cl/distorsion.mp3"),
        Station("Club Dance Chile","Dance y electrónica","https://audio.bitsur.cl/8002/stream"),
        Station("La Retro 80s Chile","Éxitos de los 80","https://s2.radio.co:80/s9ecef4f68/listen"),
        Station("Radio Retro Online","80s, dance y pop","https://sonic.streamingchilenos.com/8138/stream")
    )
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor=bg; window.navigationBarColor=bg
        val root=LinearLayout(this).apply { orientation=1; setPadding(20,28,20,24); setBackgroundColor(bg) }
        root.addView(label("ON THE ROAD",27f,Color.WHITE,true))
        root.addView(label("MEDIA  •  YOUR MEDIA. YOUR ROAD.",12f,muted,false).apply { setPadding(0,4,0,22) })
        val box=LinearLayout(this).apply { orientation=1; gravity=Gravity.CENTER; setPadding(20,24,20,22); setBackgroundColor(panel) }
        box.addView(label("▂ ▅ ▇ ▆ ▃ ▅ ▇",30f,red,true).apply { setBackgroundColor(Color.rgb(17,19,25)); setPadding(12,42,12,42) },LinearLayout.LayoutParams(-1,-2))
        box.addView(label("REPRODUCTOR MUSICAL",12f,red,true).apply { setPadding(0,22,0,8) })
        box.addView(label("Tu música, en el camino",21f,Color.WHITE,true))
        status=label("Selecciona una radio para comenzar",14f,muted,false).apply { setPadding(0,8,0,14) }
        box.addView(status)
        box.addView(TextView(this).apply { text="■  DETENER RADIO"; textSize=14f; setTextColor(Color.WHITE); gravity=Gravity.CENTER; setBackgroundColor(Color.rgb(43,48,59)); setPadding(22,13,22,13); setOnClickListener { stopRadio() } })
        root.addView(box,params(20))
        root.addView(label("RADIOS EN VIVO",17f,Color.WHITE,true).apply { setPadding(0,0,0,12) })
        root.addView(label("Toca una emisora para escucharla",13f,muted,false).apply { setPadding(0,0,0,12) })
        stations.forEach { s -> root.addView(stationCard(s)) }
        root.addView(section("SPOTIFY","Conexión y controles oficiales: en desarrollo"))
        root.addView(section("FAVORITOS","Guardar emisoras: próximamente"))
        root.addView(label("VERSIÓN DE PRUEBA 0.3.0",11f,muted,false).apply { setPadding(0,24,0,0) })
        setContentView(ScrollView(this).apply { setBackgroundColor(bg); addView(root) })
    }
    private fun stationCard(s:Station):View {
        val v=LinearLayout(this).apply { orientation=1; setPadding(18,16,18,16); setBackgroundColor(panel); isClickable=true; isFocusable=true; setOnClickListener { playRadio(s) } }
        v.addView(label(s.name,16f,Color.WHITE,true))
        v.addView(label(s.genre+"  •  TOCAR PARA ESCUCHAR",12f,muted,false).apply { setPadding(0,7,0,0) })
        return v.apply { layoutParams=params(10) }
    }
    private fun playRadio(s:Station) {
        stopRadio(); status?.text="Conectando con "+s.name+"…"
        try {
            player=MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(s.url)
                setOnPreparedListener { it.start(); status?.text="EN VIVO  •  "+s.name }
                setOnErrorListener { _,_,_ -> status?.text="No se pudo conectar con "+s.name; Toast.makeText(this@MainActivity,"Emisora no disponible en este momento",Toast.LENGTH_LONG).show(); stopRadio(); true }
                prepareAsync()
            }
        } catch(e:Exception) { status?.text="Error al abrir la emisora"; Toast.makeText(this,"No se pudo iniciar la radio",Toast.LENGTH_LONG).show(); stopRadio() }
    }
    private fun stopRadio() { try { player?.stop() } catch(_:Exception) {}; player?.release(); player=null; status?.text="Radio detenida" }
    override fun onDestroy() { stopRadio(); super.onDestroy() }
    private fun label(t:String,z:Float,c:Int,b:Boolean)=TextView(this).apply { text=t; textSize=z; setTextColor(c); gravity=Gravity.CENTER; if(b)setTypeface(null,android.graphics.Typeface.BOLD) }
    private fun section(h:String,d:String):View { val v=LinearLayout(this).apply { orientation=1; setPadding(18,16,18,16); setBackgroundColor(panel) }; v.addView(label(h,16f,Color.WHITE,true)); v.addView(label(d,13f,muted,false).apply { setPadding(0,7,0,0) }); return v.apply { layoutParams=params(12) } }
    private fun params(bottom:Int)=LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=bottom }
}