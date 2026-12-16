package com.dilan.liquidglass

import android.app.*
import android.content.*
import android.content.res.ColorStateList
import android.content.pm.ResolveInfo
import android.graphics.*
import android.graphics.drawable.*
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.*
import android.view.animation.LinearInterpolator
import android.widget.*
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.max

class MainActivity : Activity() {
    private lateinit var root: FrameLayout
    private lateinit var page: LinearLayout
    private lateinit var grid: GridLayout
    private lateinit var customize: LinearLayout
    private lateinit var track: TextView
    private lateinit var artist: TextView
    private lateinit var album: ImageView
    private lateinit var play: ImageView
    private var controller: MediaController? = null
    private var editing = false
    private var expanded = false
    private var fullPreview = true
    private var title = "Liquid Glass"
    private var message = ""
    private val hidden = mutableSetOf<String>()
    private val shakes = mutableListOf<ObjectAnimator>()
    private val prefs by lazy { getSharedPreferences("launcher", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        immersive()
        fullPreview = prefs.getBoolean("full_text_preview", true)
        hidden.addAll(prefs.getStringSet("hidden_apps", emptySet()) ?: emptySet())
        build()
        val filter = IntentFilter(NotificationBridge.ACTION_NOTIFICATION)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                title = intent?.getStringExtra("title") ?: "Notification"
                message = intent?.getStringExtra("text") ?: ""
                updateIsland()
            }
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(receiver, filter)
        root.setTag(receiver)
        refreshApps()
        loadWallpaper()
        if (!hasNotificationAccess()) root.postDelayed({
            if (!isFinishing) AlertDialog.Builder(this).setTitle("Enable live notifications?")
                .setMessage("Notification access powers message previews and music controls.")
                .setPositiveButton("Enable") { _, _ -> startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                .setNegativeButton("Later", null).show()
        }, 700)
    }

    private fun immersive() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let {
                it.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); if (hasFocus) immersive() }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun txt(s: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) =
        TextView(this).apply { text=s; textSize=size; setTextColor(color); gravity=Gravity.CENTER; if(bold)setTypeface(typeface,1) }
    private fun glass(radius: Int = 24, alpha: Int = 42) = PrismGlass(radius, alpha)
    private fun img(res: Int, desc: String) = ImageView(this).apply {
        setImageResource(res); contentDescription=desc; setColorFilter(Color.WHITE); scaleType=ImageView.ScaleType.CENTER_INSIDE
        background=RippleDrawable(ColorStateList.valueOf(Color.argb(50,255,255,255)),null,null)
    }

    private fun build() {
        root = FrameLayout(this).apply {
            background=GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5,9,20),Color.rgb(18,31,59),Color.rgb(7,17,32)))
            isLongClickable=true; setOnLongClickListener { enterEdit(); true }
        }
        val wallpaper=ImageView(this).apply { tag="wallpaper"; scaleType=ImageView.ScaleType.CENTER_CROP; alpha=.78f }
        root.addView(wallpaper,FrameLayout.LayoutParams(-1,-1))
        root.addView(View(this).apply { background=GradientDrawable(GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.argb(70,93,170,255),Color.TRANSPARENT,Color.argb(35,170,90,255))) },
            FrameLayout.LayoutParams(-1,-1))
        page=LinearLayout(this).apply {
            orientation=1; setPadding(dp(22),dp(42),dp(22),dp(20)); isLongClickable=true
            setOnLongClickListener { enterEdit(); true }
        }
        root.addView(page,FrameLayout.LayoutParams(-1,-1))
        val status=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL }
        status.addView(txt(SimpleDateFormat("HH:mm",Locale.getDefault()).format(Date()),13f,Color.WHITE,true),
            LinearLayout.LayoutParams(0,dp(22),1f))
        status.addView(txt("●   ▮▮   ▰",11f,Color.WHITE,true))
        page.addView(status)
        val island=LinearLayout(this).apply {
            tag="island"; orientation=1; gravity=Gravity.CENTER; background=GradientDrawable().apply {
                cornerRadius=dp(28).toFloat(); setColor(Color.rgb(3,5,12)); setStroke(dp(1),Color.argb(150,255,255,255))
            }; setPadding(dp(18),dp(9),dp(18),dp(9)); elevation=dp(18).toFloat()
            isClickable=true; isLongClickable=true
            setOnClickListener { expanded=!expanded; updateIsland() }
            setOnLongClickListener { islandOptions(); true }
        }
        island.addView(txt("●   Liquid Glass",12f,Color.WHITE,true))
        page.addView(island,LinearLayout.LayoutParams(dp(178),-2).apply { gravity=Gravity.CENTER; topMargin=dp(8) })
        page.addView(txt(SimpleDateFormat("EEEE, d MMMM",Locale.getDefault()).format(Date()),13f,Color.argb(210,225,232,248)),
            LinearLayout.LayoutParams(-1,dp(24)).apply { topMargin=dp(13) })
        homeHero()
        mediaCard()
        val appsHeader=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL }
        appsHeader.addView(txt("YOUR APPS",10f,Color.argb(190,218,228,248),true),LinearLayout.LayoutParams(0,dp(24),1f))
        appsHeader.addView(txt("EDIT HOME",9f,Color.rgb(154,190,255),true).apply {
            setOnClickListener { enterEdit() }
        })
        page.addView(appsHeader,LinearLayout.LayoutParams(-1,dp(25)).apply { topMargin=dp(12) })
        val search=LinearLayout(this).apply {
            gravity=Gravity.CENTER_VERTICAL; background=glass(22,36); setPadding(dp(15),0,dp(15),0)
            isClickable=true; setOnClickListener { searchApps() }
        }
        search.addView(img(android.R.drawable.ic_menu_search,"Search"),LinearLayout.LayoutParams(dp(24),dp(24)))
        search.addView(txt("Search apps",14f,Color.argb(220,255,255,255)),
            LinearLayout.LayoutParams(0,-1,1f).apply { leftMargin=dp(12) })
        search.addView(img(android.R.drawable.ic_btn_speak_now,"Voice search"),LinearLayout.LayoutParams(dp(24),dp(24)))
        page.addView(search,LinearLayout.LayoutParams(-1,dp(46)).apply { topMargin=dp(12) })
        val scroll=ScrollView(this).apply { isVerticalScrollBarEnabled=false; clipToPadding=false; isLongClickable=true; setOnLongClickListener { enterEdit(); true } }
        grid=GridLayout(this).apply { columnCount=4; setPadding(0,dp(12),0,dp(8)) }
        scroll.addView(grid); page.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val dock=LinearLayout(this).apply {
            tag="dock"; gravity=Gravity.CENTER; background=glass(27,48); setPadding(dp(10),dp(9),dp(10),dp(9)); elevation=dp(22).toFloat()
        }
        page.addView(dock,LinearLayout.LayoutParams(-1,dp(76)).apply { topMargin=dp(10) })
        buildDock(dock)
        customize=LinearLayout(this).apply {
            orientation=1; gravity=Gravity.CENTER; visibility=View.GONE
            background=GradientDrawable().apply { cornerRadius=dp(17).toFloat(); setColor(Color.argb(220,18,25,46)); setStroke(dp(1),Color.argb(160,255,255,255)) }
            elevation=dp(22).toFloat(); setPadding(dp(8),dp(12),dp(8),dp(10))
            isClickable=true; setOnClickListener { customizeDialog() }
        }
        customize.addView(img(android.R.drawable.ic_menu_manage,"Customize"),LinearLayout.LayoutParams(dp(24),dp(24)))
        customize.addView(txt("Customize",10f,Color.WHITE,true),LinearLayout.LayoutParams(dp(68),dp(23)))
        root.addView(customize,FrameLayout.LayoutParams(dp(86),dp(74),Gravity.CENTER_VERTICAL or Gravity.LEFT).apply { leftMargin=dp(3) })
        root.setOnClickListener { if(editing) exitEdit() }
        setContentView(root)
    }

    private fun homeHero() {
        val card=LinearLayout(this).apply {
            orientation=1; background=glass(28,42); setPadding(dp(19),dp(15),dp(19),dp(15))
            elevation=dp(9).toFloat()
        }
        val top=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL }
        top.addView(txt("GOOD EVENING",9f,Color.argb(195,220,231,250),true),LinearLayout.LayoutParams(0,dp(18),1f))
        top.addView(txt("HOME  /  01",9f,Color.rgb(155,190,255),true))
        card.addView(top)
        val clock=txt(SimpleDateFormat("HH:mm",Locale.getDefault()).format(Date()),48f,Color.WHITE,true).apply {
            gravity=Gravity.LEFT; letterSpacing=-.035f
        }
        card.addView(clock,LinearLayout.LayoutParams(-1,dp(60)).apply { topMargin=dp(1) })
        val bottom=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL }
        val date=txt(SimpleDateFormat("EEEE, d MMMM",Locale.getDefault()).format(Date()),12f,Color.argb(225,235,240,255))
        date.gravity=Gravity.LEFT
        bottom.addView(date,LinearLayout.LayoutParams(0,dp(22),1f))
        bottom.addView(txt("PERSONAL SPACE",8f,Color.argb(170,210,224,250),true))
        card.addView(bottom)
        page.addView(card,LinearLayout.LayoutParams(-1,dp(118)).apply { topMargin=dp(13) })
    }

    private fun buildDock(dock: LinearLayout) {
        dock.removeAllViews()
        listOf("Phone","Messages","Browser","Camera").forEach { name ->
            val info=findApp(name)
            val item=FrameLayout(this).apply {
                isClickable=true; background=RippleDrawable(ColorStateList.valueOf(Color.argb(65,255,255,255)),null,null)
                setOnClickListener { if(info!=null) openApp(info.activityInfo.packageName) else if(name=="Phone") startActivity(Intent(Intent.ACTION_DIAL)) }
                setOnLongClickListener { enterEdit(); Toast.makeText(this@MainActivity,"Dock shortcuts",Toast.LENGTH_SHORT).show(); true }
            }
            val icon=ImageView(this).apply {
                if(info!=null) setImageDrawable(info.loadIcon(packageManager)) else setImageResource(android.R.drawable.sym_action_call)
                scaleType=ImageView.ScaleType.FIT_CENTER
            }
            item.addView(icon,FrameLayout.LayoutParams(dp(43),dp(43),Gravity.CENTER))
            dock.addView(item,LinearLayout.LayoutParams(0,-1,1f).apply { setMargins(dp(4),0,dp(4),0) })
        }
    }

    private fun findApp(name:String):ResolveInfo? {
        val q=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(q,0).firstOrNull {
            it.activityInfo.packageName!=packageName && it.loadLabel(packageManager).toString().contains(name,true)
        }
    }
    private fun refreshApps() {
        if(!::grid.isInitialized)return
        grid.removeAllViews()
        val q=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps=packageManager.queryIntentActivities(q,0).filter {
            it.activityInfo.packageName!=packageName && it.activityInfo.packageName !in hidden
        }.distinctBy{it.activityInfo.packageName}.sortedBy{it.loadLabel(packageManager).toString().lowercase(Locale.getDefault())}
        val width=max(dp(76),(resources.displayMetrics.widthPixels-dp(44))/4)
        apps.forEach { info ->
            val cell=LinearLayout(this).apply {
                orientation=1; gravity=Gravity.CENTER; isClickable=true; isLongClickable=true
                setPadding(dp(3),dp(10),dp(3),dp(9))
                background=RippleDrawable(ColorStateList.valueOf(Color.argb(45,255,255,255)),null,null)
                setOnClickListener { if(editing) appOptions(info) else openApp(info.activityInfo.packageName) }
                setOnLongClickListener { enterEdit(); appOptions(info); true }
            }
            cell.addView(ImageView(this).apply { setImageDrawable(info.loadIcon(packageManager)); scaleType=ImageView.ScaleType.FIT_CENTER; elevation=dp(5).toFloat() },
                LinearLayout.LayoutParams(dp(60),dp(60)))
            cell.addView(txt(info.loadLabel(packageManager).toString(),11f),LinearLayout.LayoutParams(-1,dp(22)).apply{topMargin=dp(4)})
            grid.addView(cell,GridLayout.LayoutParams().apply{this.width=width;height=dp(101);setGravity(Gravity.CENTER)})
        }
        if(editing) shakeIcons()
    }

    private fun enterEdit() {
        if(editing)return
        editing=true; customize.visibility=View.VISIBLE; customize.alpha=0f
        customize.animate().alpha(1f).setDuration(180).start()
        refreshApps()
        Toast.makeText(this,"Tap an app to edit it",Toast.LENGTH_SHORT).show()
    }
    private fun exitEdit() {
        editing=false; shakes.forEach{it.cancel()}; shakes.clear()
        for(i in 0 until grid.childCount) grid.getChildAt(i).rotation=0f
        customize.animate().alpha(0f).setDuration(150).withEndAction{customize.visibility=View.GONE}.start()
        refreshApps()
    }
    private fun shakeIcons() {
        shakes.forEach{it.cancel()};shakes.clear()
        for(i in 0 until grid.childCount) {
            val a=ObjectAnimator.ofPropertyValuesHolder(grid.getChildAt(i),PropertyValuesHolder.ofFloat("rotation",-1.7f,1.7f,-1.7f))
            a.duration=190;a.repeatCount=ObjectAnimator.INFINITE;a.interpolator=LinearInterpolator();a.startDelay=(i%5)*55L;a.start();shakes.add(a)
        }
    }
    private fun appOptions(info:ResolveInfo) {
        val pkg=info.activityInfo.packageName
        AlertDialog.Builder(this).setTitle(info.loadLabel(packageManager))
            .setItems(arrayOf("Remove from Home","App info","Uninstall")){_,which->
                when(which){
                    0->{hidden.add(pkg);prefs.edit().putStringSet("hidden_apps",hidden.toSet()).apply();refreshApps()}
                    1->startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$pkg")))
                    2->startActivity(Intent(Intent.ACTION_DELETE,Uri.parse("package:$pkg")))
                }
            }.setNegativeButton("Cancel",null).show()
    }
    private fun openApp(pkg:String) {
        packageManager.getLaunchIntentForPackage(pkg)?.let {
            startActivity(it);overridePendingTransition(android.R.anim.fade_in,android.R.anim.fade_out)
        }
    }
    private fun searchApps() {
        val input=EditText(this).apply{hint="Type an app name"}
        AlertDialog.Builder(this).setTitle("Search apps").setView(input).setPositiveButton("Search"){_,_->
            val q=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val app=packageManager.queryIntentActivities(q,0).firstOrNull{it.loadLabel(packageManager).toString().contains(input.text,true)}
            if(app!=null)openApp(app.activityInfo.packageName) else Toast.makeText(this,"No matching app",Toast.LENGTH_SHORT).show()
        }.setNegativeButton("Cancel",null).show()
    }

    private fun customizeDialog() {
        val items=arrayOf("Choose a photo","Midnight blue","Aurora violet","Deep ocean","Restore default","Restore removed apps")
        AlertDialog.Builder(this).setTitle("Customize Home Screen").setItems(items){_,i->
            when(i){
                0->{val pick=Intent(Intent.ACTION_OPEN_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);type="image/*";addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)};startActivityForResult(pick,741)}
                1->setGradient(intArrayOf(Color.rgb(7,15,38),Color.rgb(32,56,105),Color.rgb(8,35,51)))
                2->setGradient(intArrayOf(Color.rgb(18,10,40),Color.rgb(74,45,115),Color.rgb(18,24,55)))
                3->setGradient(intArrayOf(Color.rgb(4,24,37),Color.rgb(7,77,91),Color.rgb(5,23,48)))
                4->{prefs.edit().remove("wallpaper_uri").apply();root.findViewWithTag<ImageView>("wallpaper")?.setImageDrawable(null);setGradient(intArrayOf(Color.rgb(8,15,34),Color.rgb(36,43,88),Color.rgb(7,40,55)))}
                5->{hidden.clear();prefs.edit().remove("hidden_apps").apply();refreshApps()}
            }
            if(editing)exitEdit()
        }.setNegativeButton("Cancel",null).show()
    }
    private fun setGradient(colors:IntArray) {
        root.background=GradientDrawable(GradientDrawable.Orientation.TL_BR,colors)
        root.findViewWithTag<ImageView>("wallpaper")?.setImageDrawable(null)
        prefs.edit().remove("wallpaper_uri").apply()
    }
    @Deprecated("Android 11 compatibility")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode==741&&resultCode==RESULT_OK){
            val uri=data?.data?:return
            runCatching{contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)}
            prefs.edit().putString("wallpaper_uri",uri.toString()).apply();applyWallpaper(uri)
        }
    }
    private fun loadWallpaper(){prefs.getString("wallpaper_uri",null)?.let{runCatching{applyWallpaper(Uri.parse(it))}}}
    private fun applyWallpaper(uri:Uri){
        root.findViewWithTag<ImageView>("wallpaper")?.setImageURI(uri)
        root.background=ColorDrawable(Color.rgb(7,10,22))
    }

    private fun updateIsland() {
        val island=root.findViewWithTag<LinearLayout>("island")?:return
        val body=if(fullPreview)message else message.take(70)
        val content=if(expanded) "$title\n$body\n\nTap to collapse" else if(message.isBlank()) "Liquid Glass" else "$title  ·  ${message.take(38)}"
        (island.getChildAt(0) as TextView).apply{text=content;maxLines=if(expanded)12 else 1;textSize=if(expanded)13f else 12f}
        island.layoutParams.width=dp(if(expanded)310 else 178)
        island.setPadding(dp(18),dp(if(expanded)15 else 9),dp(18),dp(if(expanded)15 else 9))
    }
    private fun islandOptions(){
        val options=arrayOf(if(fullPreview)"Compact message previews" else "Show full message text","Manage notification access")
        AlertDialog.Builder(this).setTitle("Dynamic Island").setItems(options){_,i->
            if(i==0){fullPreview=!fullPreview;prefs.edit().putBoolean("full_text_preview",fullPreview).apply();updateIsland()}
            else startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }.setNegativeButton("Close",null).show()
    }
    private fun hasNotificationAccess():Boolean=Settings.Secure.getString(contentResolver,"enabled_notification_listeners").orEmpty().contains(packageName)

    private fun mediaCard() {
        val card=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL;background=glass(25,55);setPadding(dp(10),dp(9),dp(7),dp(9));elevation=dp(8).toFloat()}
        val artFrame=FrameLayout(this).apply{
            background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(Color.rgb(96,60,160),Color.rgb(24,105,135))).apply{cornerRadius=dp(16).toFloat()}
            clipToOutline=true
        }
        album=ImageView(this).apply{setImageResource(android.R.drawable.ic_media_play);setColorFilter(Color.WHITE);scaleType=ImageView.ScaleType.CENTER_CROP}
        artFrame.addView(album,FrameLayout.LayoutParams(-1,-1))
        artFrame.addView(View(this).apply{background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(Color.argb(95,255,255,255),Color.TRANSPARENT))},FrameLayout.LayoutParams(-1,-1))
        card.addView(artFrame,LinearLayout.LayoutParams(dp(58),dp(58)))
        val info=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER_VERTICAL}
        val eyebrow=txt("NOW PLAYING",8f,Color.rgb(125,220,255),true).apply{gravity=Gravity.LEFT}
        track=TextView(this).apply{text="Your music";textSize=13f;setTextColor(Color.WHITE);setTypeface(typeface,1);maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END}
        artist=TextView(this).apply{text="Connect your music";textSize=10f;setTextColor(Color.argb(205,235,240,255));maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END}
        info.addView(eyebrow);info.addView(track);info.addView(artist)
        card.addView(info,LinearLayout.LayoutParams(0,-2,1f).apply{leftMargin=dp(10);rightMargin=dp(4)})
        val controls=LinearLayout(this).apply{gravity=Gravity.CENTER}
        val prev=img(android.R.drawable.ic_media_previous,"Previous")
        play=img(android.R.drawable.ic_media_play,"Play or pause")
        val next=img(android.R.drawable.ic_media_next,"Next")
        controls.addView(prev,LinearLayout.LayoutParams(dp(27),dp(38)))
        controls.addView(play,LinearLayout.LayoutParams(dp(31),dp(38)))
        controls.addView(next,LinearLayout.LayoutParams(dp(27),dp(38)))
        prev.setOnClickListener{controller?.transportControls?.skipToPrevious();card.postDelayed({refreshMedia()},250)}
        next.setOnClickListener{controller?.transportControls?.skipToNext();card.postDelayed({refreshMedia()},250)}
        play.setOnClickListener{
            val c=controller
            if(c==null)openMusic() else if(c.playbackState?.state==android.media.session.PlaybackState.STATE_PLAYING)c.transportControls.pause() else c.transportControls.play()
            card.postDelayed({refreshMedia()},250)
        }
        card.addView(controls)
        card.setOnClickListener{val pkg=controller?.packageName;val launch=if(pkg==null)null else packageManager.getLaunchIntentForPackage(pkg);if(launch!=null)startActivity(launch)else openMusic()}
        page.addView(card,LinearLayout.LayoutParams(-1,dp(78)).apply{topMargin=dp(10)})
        refreshMedia()
    }
    private fun refreshMedia(){
        if(!::track.isInitialized)return
        if(!hasNotificationAccess()){controller=null;track.text="Your music";artist.text="Enable notification access";play.setImageResource(android.R.drawable.ic_media_play);return}
        try{
            val manager=getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val sessions=manager.getActiveSessions(ComponentName(this,NotificationBridge::class.java))
            val c=sessions.firstOrNull{it.playbackState?.state==android.media.session.PlaybackState.STATE_PLAYING}?:sessions.firstOrNull()
            controller=c
            if(c==null){track.text="Nothing playing";artist.text="Start music in any app";return}
            val metadata=c.metadata
            track.text=metadata?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE)?:c.packageName
            artist.text=metadata?.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST)?:"Now playing"
            val playing=c.playbackState?.state==android.media.session.PlaybackState.STATE_PLAYING
            play.setImageResource(if(playing)android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
            val art=metadata?.getBitmap(android.media.MediaMetadata.METADATA_KEY_ART)?:metadata?.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART)
            if(art!=null)album.setImageBitmap(art)
        }catch(_:Exception){track.text="Music player";artist.text="No active media session"}
    }
    private fun openMusic(){
        val q=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val app=packageManager.queryIntentActivities(q,0).firstOrNull{val n=it.loadLabel(packageManager).toString();n.contains("Spotify",true)||n.contains("YouTube Music",true)||n.contains("Music",true)}
        if(app!=null)openApp(app.activityInfo.packageName)else Toast.makeText(this,"Open your music app to start playback",Toast.LENGTH_SHORT).show()
    }
    override fun onResume(){super.onResume();if(::grid.isInitialized)refreshApps();if(::track.isInitialized)refreshMedia()}
    override fun onDestroy(){
        shakes.forEach{it.cancel()}
        (root.getTag() as? BroadcastReceiver)?.let{runCatching{unregisterReceiver(it)}}
        super.onDestroy()
    }
}

private class PrismGlass(private val radiusDp:Int,private val opacity:Int):Drawable(){
    private val fill=Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE;strokeWidth=1.1f}
    override fun draw(canvas:Canvas){
        val r=RectF(bounds);val radius=radiusDp*android.content.res.Resources.getSystem().displayMetrics.density
        val path=Path().apply{addRoundRect(r,radius,radius,Path.Direction.CW)}
        canvas.save();canvas.clipPath(path)
        fill.shader=LinearGradient(r.left,r.top,r.right,r.bottom,
            intArrayOf(Color.argb(opacity,230,239,255),Color.argb(opacity/3,110,154,220),Color.argb(opacity/2,210,225,255),Color.argb(opacity/4,120,145,205)),
            floatArrayOf(0f,.36f,.68f,1f),Shader.TileMode.CLAMP)
        canvas.drawRect(r,fill)
        fill.shader=LinearGradient(r.left,r.top,r.right,r.bottom,
            intArrayOf(Color.TRANSPARENT,Color.argb(30,170,205,255),Color.argb(42,215,235,255),Color.argb(26,125,165,255),Color.TRANSPARENT),
            floatArrayOf(0f,.28f,.5f,.72f,1f),Shader.TileMode.CLAMP)
        canvas.rotate(-18f,r.centerX(),r.centerY());canvas.drawRect(RectF(r.left-r.width(),r.top,r.right+r.width(),r.bottom),fill)
        canvas.restore();fill.shader=null
        rim.shader=LinearGradient(r.left,r.top,r.right,r.bottom,
            intArrayOf(Color.argb(190,255,255,255),Color.argb(70,120,205,255),Color.argb(155,255,255,255),Color.argb(75,190,135,255)),null,Shader.TileMode.CLAMP)
        canvas.drawRoundRect(r,radius,radius,rim);rim.shader=null
    }
    override fun setAlpha(alpha:Int){fill.alpha=alpha;invalidateSelf()}
    override fun setColorFilter(colorFilter:ColorFilter?){fill.colorFilter=colorFilter;invalidateSelf()}
    @Deprecated("Deprecated") override fun getOpacity()=PixelFormat.TRANSLUCENT
}
