package com.smartbook.samples.android

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.graphics.BitmapFactory
import android.widget.*
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class MainActivity: Activity() {
 private val worker=Executors.newSingleThreadExecutor()
 private lateinit var layout:LinearLayout
 private lateinit var status:TextView
 private lateinit var vault:Vault
 private var paymentId=""
 private var completing=false
 private val backend=BuildConfig.BACKEND_URL.trimEnd('/')
 override fun onCreate(state:Bundle?){super.onCreate(state);vault=Vault();layout=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(28,60,28,28)};val scroll=ScrollView(this);scroll.addView(layout);setContentView(scroll);status=TextView(this).apply{textSize=22f;text="Smartbook + SmarteePay"};layout.addView(status);button("Login with Smartbook"){login()};button("Pay LKR 10.00 with SmarteePay"){checkout()};button("Refresh payment status"){refresh()};button("Sign out"){job{api("/api/logout",JSONObject(),true);vault.remove("session");show("Signed out")}};intent?.data?.let{complete(it)};if(vault.get("session")!=null)job{val me=api("/api/me",authenticated=true);show("Signed in: "+me.getJSONObject("user").optString("name",me.getJSONObject("user").getString("sub")))}}
 override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent);intent.data?.let{complete(it)}}
 private fun button(label:String,action:()->Unit){layout.addView(Button(this).apply{text=label;setOnClickListener{action()}})}
 private fun show(text:String){runOnUiThread{status.text=text}}
 private fun job(action:()->Unit){worker.execute{try{action()}catch(error:Exception){show(error.message ?: "Request failed")}}}
 private fun b64(bytes:ByteArray)=Base64.encodeToString(bytes,Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
 private fun api(path:String,body:JSONObject?=null,authenticated:Boolean=false):JSONObject {
  val url=URL(backend+path);require(url.protocol=="https"){"Configure an HTTPS backend"};val connection=url.openConnection() as HttpsURLConnection
  try {connection.requestMethod=if(body==null)"GET" else "POST";connection.connectTimeout=10000;connection.readTimeout=10000;connection.instanceFollowRedirects=false;connection.setRequestProperty("Accept","application/json");connection.setRequestProperty("Content-Type","application/json");if(authenticated){val token=vault.get("session")?:error("Sign in first");connection.setRequestProperty("Authorization","Bearer $token")};if(body!=null){connection.doOutput=true;connection.outputStream.use{it.write(body.toString().toByteArray(Charsets.UTF_8))}};val code=connection.responseCode;val source=if(code in 200..299)connection.inputStream else connection.errorStream;val text=source?.bufferedReader()?.use{it.readText()}?:"{}";val result=JSONObject(text);if(code !in 200..299){if(code==401)vault.remove("session");error(result.optString("error","Request failed"))};return result}finally{connection.disconnect()}
 }
 private fun login(){job{val bytes=ByteArray(32);SecureRandom().nextBytes(bytes);val verifier=b64(bytes);val challenge=b64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)));val start=api("/mobile/start",JSONObject().put("code_challenge",challenge));val url=Uri.parse(start.getString("login_url"));val configured=Uri.parse(backend);require(url.scheme=="https"&&url.host==configured.host&&url.port==configured.port&&url.path=="/mobile/login"){"Unexpected login URL"};vault.set("flow",JSONObject().put("request_id",start.getString("request_id")).put("verifier",verifier).toString());runOnUiThread{startActivity(Intent(Intent.ACTION_VIEW,url))}}}
 private fun complete(uri:Uri){if(completing)return;completing=true;job{try{require(uri.scheme=="smartbook-android-native-sample"&&uri.host=="auth"&&uri.path=="/complete"){"Unexpected login redirect"};val flow=JSONObject(vault.get("flow")?:error("Login expired"));require(uri.getQueryParameter("handoff")==flow.getString("request_id")){"Login handoff mismatch"};val result=api("/mobile/complete",flow);vault.set("session",result.getString("session_token"));vault.remove("flow");show("Signed in: "+result.getJSONObject("user").optString("name",result.getJSONObject("user").getString("sub")))}finally{completing=false}}}
 private fun checkout(){job{render(api("/api/checkout",JSONObject(),true))}}
 private fun refresh(){if(paymentId.isNotEmpty())job{render(api("/api/payments/$paymentId",authenticated=true))}}
 private fun render(payment:JSONObject){paymentId=payment.getString("payment_id");show(payment.getString("mode")+" · "+payment.getString("status"));val image=payment.optString("qr_data_url");val link=payment.optString("app_url");runOnUiThread{if(image.startsWith("data:image/png;base64,")){val bytes=Base64.decode(image.substringAfter(','),Base64.DEFAULT);layout.addView(ImageView(this).apply{setImageBitmap(BitmapFactory.decodeByteArray(bytes,0,bytes.size));adjustViewBounds=true;contentDescription="Approve checkout in Smartbook"})};if(link.startsWith("sbapp://service/auth-service/"))button("Approve in Smartbook"){startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(link)))}}}
 inner class Vault {
  private val prefs=getSharedPreferences("smartbook-secure",MODE_PRIVATE)
  private val alias="smartbook-sample-session"
  private fun key():SecretKey{val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)};if(store.containsAlias(alias))return store.getKey(alias,null) as SecretKey;return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())}.generateKey()}
  fun set(name:String,value:String){val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());val encrypted=cipher.doFinal(value.toByteArray(Charsets.UTF_8));prefs.edit().putString(name,Base64.encodeToString(cipher.iv,Base64.NO_WRAP)+"."+Base64.encodeToString(encrypted,Base64.NO_WRAP)).commit()}
  fun get(name:String):String?{val value=prefs.getString(name,null)?:return null;return try{val parts=value.split('.');val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)));String(cipher.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),Charsets.UTF_8)}catch(_:Exception){remove(name);null}}
  fun remove(name:String){prefs.edit().remove(name).commit()}
 }
}
