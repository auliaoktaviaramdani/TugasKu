# TugasKu

Aplikasi Android untuk mencatat dan memantau tugas kuliah. Data tugas disimpan di cloud dan tampil secara realtime, setiap pengguna hanya bisa melihat tugasnya sendiri, dan pengingat dikirim lewat notifikasi push.

---

## Fitur

**Autentikasi (Firebase Authentication)**
- Registrasi akun dengan email dan password (password minimal 6 karakter, ada konfirmasi password)
- Login dengan email dan password
- Sesi login tersimpan, jadi pengguna yang sudah login langsung masuk ke halaman utama
- Lupa password (reset lewat email)
- Logout

**Manajemen tugas (Cloud Firestore)**
- Tambah tugas: judul, mata kuliah, dan deadline
- Ubah dan hapus tugas (hapus dengan dialog konfirmasi)
- Tandai tugas selesai atau belum selesai
- Data tampil **realtime**, perubahan langsung muncul tanpa refresh
- Tugas diurutkan: belum selesai di atas, lalu berdasarkan deadline terdekat
- Banner ringkasan progres, contohnya "3 dari 5 tugas selesai" beserta persentasenya

**Filter data**
- Filter tugas: **Semua**, **Belum selesai**, **Selesai**
- Bisa dipilih lewat chip maupun tombol ikon filter
- Tampilan kosong yang menyesuaikan filter yang aktif

**Notifikasi push (Firebase Cloud Messaging)**
- Menerima notifikasi dari Firebase Console, termasuk notifikasi dengan gambar
- Notifikasi saat aplikasi di foreground maupun background
- Mengetuk notifikasi membuka aplikasi
- Meminta izin notifikasi pada Android 13 ke atas

**Keamanan data**
- Security Rules Firestore membatasi akses: setiap dokumen di collection `tasks` hanya bisa dibaca, diubah, dan dihapus oleh pemiliknya (`userId == auth.uid`)

---

## Tampilan Aplikasi

<table>
  <tr>
    <th align="center">Login</th>
    <th align="center">Registrasi</th>
    <th align="center">Halaman Utama</th>
  </tr>
  <tr>
    <td align="center"><img src="screenshots/login.png" width="220" height="463" alt="Login"></td>
    <td align="center"><img src="screenshots/register.png" width="220" height="463" alt="Registrasi"></td>
    <td align="center"><img src="screenshots/halaman-utama.png" width="220" height="463" alt="Halaman Utama"></td>
  </tr>
</table>

## Teknologi

| Komponen | Keterangan |
| --- | --- |
| Bahasa | Kotlin |
| UI | View XML (Material Components), bukan Jetpack Compose |
| Package / applicationId | `com.aor.tugasku` |
| minSdk / targetSdk | 24 / 37 |
| Firebase BoM | 33.10.0 |
| Layanan Firebase | Authentication, Cloud Firestore, Cloud Messaging |
| Build system | Gradle (Kotlin DSL) dengan version catalog |

---

## Struktur Proyek

```
TugasKu/
├── app/
│   ├── google-services.json            # konfigurasi Firebase
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/aor/tugasku/
│       │   ├── LoginActivity.kt                # login dan reset password
│       │   ├── RegisterActivity.kt             # registrasi akun
│       │   ├── MainActivity.kt                 # daftar tugas, CRUD, filter, ringkasan
│       │   ├── Task.kt                         # model data tugas
│       │   ├── TaskAdapter.kt                  # adapter RecyclerView
│       │   └── MyFirebaseMessagingService.kt   # penerima notifikasi FCM
│       └── res/
│           ├── layout/                 # activity_login, activity_register, activity_main,
│           │                           # dialog_task, dialog_reset_password, item_task
│           ├── drawable/               # ikon dan background
│           └── font/                   # font Poppins
├── gradle/libs.versions.toml
├── build.gradle.kts
└── settings.gradle.kts
```

## Struktur Data Firestore

Collection: **`tasks`**

| Field | Tipe | Keterangan |
| --- | --- | --- |
| `title` | String | Judul tugas |
| `course` | String | Nama mata kuliah |
| `deadline` | Number (Long) | Waktu deadline dalam milidetik |
| `isDone` | Boolean | Status selesai |
| `userId` | String | UID pemilik tugas (dari Firebase Auth) |
| `createdAt` | Number (Long) | Waktu pembuatan dalam milidetik |

