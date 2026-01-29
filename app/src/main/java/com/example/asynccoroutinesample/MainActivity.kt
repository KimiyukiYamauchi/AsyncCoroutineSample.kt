package com.example.asynccoroutinesample

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.AdapterView
import android.widget.ListView
import android.widget.SimpleAdapter
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.annotation.UiThread
import androidx.annotation.WorkerThread
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.nio.charset.StandardCharsets

class MainActivity : AppCompatActivity() {
    // クラス内のprivate定数を宣言するためにcompanion objectブロックとする。
    companion object {
        /**
         * ログに記載するタグ用の文字列。
         */
        private const val DEBUG_TAG = "AsyncSample"

        /**
         * お天気情報のURL。
         */
        private const val WEATHERINFO_URL = "https://api.openweathermap.org/data/2.5/weather?lang=ja&units=metric"
        /**
         * お天気APIにアクセスすするためのAPI Key。
         * ※※※※※この値は各自のものに書き換える!!※※※※※
         */
        private const val APP_ID = "eb7c27d0102474166cbb717ca2dcd719"
    }

    /**
     * リストビューに表示させるリストデータ。
     */
    private var _list: MutableList<MutableMap<String, String>> = mutableListOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        _list = createList()

        val lvCityList = findViewById<ListView>(R.id.lvCityList)
        val from  = arrayOf("name")
        val to = intArrayOf(android.R.id.text1)
        val adapter = SimpleAdapter(this@MainActivity, _list,
                android.R.layout.simple_list_item_1, from, to)
        lvCityList.adapter = adapter
        lvCityList.onItemClickListener = ListItemClickListener()
    }

    /**
     * リストビューに表示させる天気ポイントリストデータを生成するメソッド。
     *
     * @return 生成された天気ポイントリストデータ。
     */
    private fun createList(): MutableList<MutableMap<String, String>> {
        var list: MutableList<MutableMap<String, String>> = mutableListOf()

        var city = mutableMapOf("name" to "札幌", "q" to "Sapporo")
        list.add(city)
        city = mutableMapOf("name" to "大阪", "q" to "Osaka")
        list.add(city)
        city = mutableMapOf("name" to "神戸", "q" to "Kobe")
        list.add(city)
        city = mutableMapOf("name" to "京都", "q" to "Kyoto")
        list.add(city)
        city = mutableMapOf("name" to "大津", "q" to "Otsu")
        list.add(city)
        city = mutableMapOf("name" to "奈良", "q" to "Nara")
        list.add(city)
        city = mutableMapOf("name" to "和歌山", "q" to "Wakayama")
        list.add(city)
        city = mutableMapOf("name" to "姫路", "q" to "Himeji")
        list.add(city)
        city = mutableMapOf("name" to "那覇", "q" to "Naha")
        list.add(city)

        return list
    }

    /**
     * リストがタップされた時の処理が記述されたリスナクラス。
     */
    private inner class ListItemClickListener: AdapterView.OnItemClickListener {
        override fun onItemClick(parent: AdapterView<*>, view: View, position: Int, id: Long) {
            val item = _list.get(position)
            val q = item.get("q")
            q?.let {
                val urlFull = "$WEATHERINFO_URL&q=$q&appid=$APP_ID"
                receiveWeatherInfo(urlFull)
            }
        }
    }

    @UiThread
    private fun receiveWeatherInfo(urlFull: String) {
        lifecycleScope.launch {
            val result = weatherInfoBackgroundRunner(urlFull)
            showWeatherInfo(result)
        }

    }

    @WorkerThread
    private suspend fun weatherInfoBackgroundRunner(url: String): String {

        val returnVal = withContext(Dispatchers.IO) {
            // 天気情報サービスから取得したJSON文字列。天気情報が格納されている。
            var result = ""
            // URLオブジェクトを生成。
            val url = URL(url)
            // URLオブジェクトからHttpURLConnectionオブジェクトを取得。
            val con = url.openConnection() as HttpURLConnection
            // 接続に使ってもよい時間を設定。
            con.connectTimeout = 1000
            // データ取得に使ってもよい時間。
            con.readTimeout = 1000
            // HTTP接続メソッドをGETに設定。
            con.requestMethod = "GET"
            try {
                // 接続。
                con.connect()
                // HttpURLConnectionオブジェクトからレスポンスデータを取得。
                val stream = con.inputStream
                // レスポンスデータであるInputStreamオブジェクトを文字列に変換。
                result = is2String(stream)
                // InputStreamオブジェクトを解放。
                stream.close()
            }
            catch(ex: SocketTimeoutException) {
                Log.w(DEBUG_TAG, "通信タイムアウト", ex)
            }
            // HttpURLConnectionオブジェクトを解放。
            con.disconnect()
            result
        }

        return returnVal
    }

    /**
     * InputStreamオブジェクトを文字列に変換するメソッド。 変換文字コードはUTF-8。
     *
     * @param stream 変換対象のInputStreamオブジェクト。
     * @return 変換された文字列。
     */
    private fun is2String(stream: InputStream): String {
        val sb = StringBuilder()
        val reader = BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8))
        var line = reader.readLine()
        while(line != null) {
            sb.append(line)
            line = reader.readLine()
        }
        reader.close()
        return sb.toString()
    }

    /**
     * 取得したお天気情報JSON文字列を解析の上、画面に表示させるメソッド。
     *
     * @param result 取得したお天気情報JSON文字列。
     */
    @UiThread
    private fun showWeatherInfo(result: String) {

        // ルートJSONオブジェクトを生成
        val rootJSON = JSONObject(result)

        // 都市名文字列を取得
        val cityName = rootJSON.getString("name")

        // 緯度経度情報JSONオブジェクトを取得
        val coordJSON = rootJSON.getJSONObject("coord")

        // 緯度情報文字列を取得
        val latitude = coordJSON.getString("lat")

        // 経度情報文字列を取得
        val longitude = coordJSON.getString("lon")

        // 天気情報JSON配列オブジェクトを取得
        val weatherJSONArray = rootJSON.getJSONArray("weather")

        // 現在の天気情報JSONオブジェクトを取得
        val weatherJSON = weatherJSONArray.getJSONObject(0)

        // 現在の天気情報文字列を取得
        val weather = weatherJSON.getString("description")

        // 最低、最高、気圧、湿度
        val mainJSON = rootJSON.getJSONObject("main")
        val temp_min = mainJSON.getString("temp_min")
        val temp_max = mainJSON.getString("temp_max")
        val pressure = mainJSON.getString("pressure")
        val humidity = mainJSON.getString("humidity")


        // 画面に表示する「〇〇の天気」文字列を生成
        val telop = cityName.toString() + "の天気"

        // 天気の詳細情報を表示する文字列を生成
        val desc = "現在は${weather}です\n" +
                "最低は${temp_min}℃、最高は${temp_max}℃です\n" +
                "湿度は${humidity}%で、気圧は${pressure}hPaです\n" +
                "緯度は${latitude}度で経度は${longitude}度です"

        // 天気情報を表示するTextViewを取得。
        val tvWeatherTelop = findViewById<TextView>(R.id.tvWeatherTelop)
        val tvWeatherDesc = findViewById<TextView>(R.id.tvWeatherDesc)
        // 天気情報を表示。
        tvWeatherTelop.text = telop
        tvWeatherDesc.text = desc
    }
}