const $=(q,p=document)=>p.querySelector(q);const $$=(q,p=document)=>[...p.querySelectorAll(q)];
let token=sessionStorage.getItem("donorin.token")||null,peran=sessionStorage.getItem("donorin.peran")||"",nama="",idPengguna=sessionStorage.getItem("donorin.id")||"",menu=[],tabAktif="Dasbor";
const tokenKey="donorin.token";
let pengendaliTampilan=new AbortController(),pengaturToast;
siapkanTema();

const pemetaanLabelEnum=new Map([
  ["PRC","Sel Darah Merah (PRC)"],["FFP","Plasma (FFP)"],
  ["TERSEDIA","Tersedia"],["DICADANGKAN","Dicadangkan"],["TERDISTRIBUSI","Terdistribusi"],
  ["KEDALUWARSA","Kedaluwarsa"],["DIBUANG","Dibuang"],
  ["MENUNGGU","Menunggu"],["SEBAGIAN","Sebagian"],["TERPENUHI","Terpenuhi"],["DITOLAK","Ditolak"],
  ["KRITIS","Kritis"],["DARURAT","Darurat"],["BIASA","Biasa"],
  ["DIAJUKAN","Menunggu konfirmasi"],["DIKONFIRMASI","Dikonfirmasi"]
]);
function labelEnum(nilai){return pemetaanLabelEnum.get(nilai)||String(nilai??"")}
function badgeStatus(nilai){
  const kelas={
    TERSEDIA:"status-aman",DICADANGKAN:"status-peringatan",TERDISTRIBUSI:"status-aman",
    KEDALUWARSA:"status-kritis",DIBUANG:"status-kritis",MENUNGGU:"status-peringatan",
    SEBAGIAN:"status-peringatan",TERPENUHI:"status-aman",DITOLAK:"status-kritis",
    DIAJUKAN:"status-peringatan",DIKONFIRMASI:"status-aman"
  }[nilai]||"status-peringatan";
  return `<span class="badge ${kelas}">${amanHtml(labelEnum(nilai))}</span>`;
}
function badgePrioritas(nilai){
  const kelas={KRITIS:"status-kritis",DARURAT:"status-peringatan",BIASA:"status-aman"}[nilai]||"status-peringatan";
  return `<span class="badge ${kelas}">${amanHtml(labelEnum(nilai))}</span>`;
}
function badgeStok(jumlah){
  const nilai=Number(jumlah);
  const label=nilai===0?"Kritis":nilai<=4?"Menipis":"Cukup";
  const kelas=nilai===0?"status-kritis":nilai<=4?"status-peringatan":"status-aman";
  return `<span class="badge ${kelas}">${label}</span>`;
}
function tampilanPeringatanStok(pesan){
  const cocok=String(pesan??"").match(/^(.+?)\s+(PRC|FFP)\s+- hanya (\d+) kantong$/);
  if(!cocok)return `<li><span class="badge status-peringatan">Menipis</span> ${amanHtml(pesan)}</li>`;
  const jumlah=Number(cocok[3]);
  return `<li>${badgeStok(jumlah)} ${amanHtml(cocok[1])} ${amanHtml(labelEnum(cocok[2]))} - hanya ${amanHtml(jumlah)} kantong</li>`;
}

async function panggil(endpoint,options={}){
  const opsi={...options,headers:{"Content-Type":"application/json",...(options.headers||{})}};
  if(token)opsi.headers.Authorization="Bearer "+token;
  if(!opsi.signal&&(opsi.method||"GET").toUpperCase()==="GET")opsi.signal=pengendaliTampilan.signal;
  const r=await fetch(endpoint,opsi);const tipe=r.headers.get("content-type")||"";
  if(tipe.includes("text/csv"))return {unduhan:await r.text()};
  const d=tipe.includes("json")?await r.json():{};
  if(!r.ok){
    if(r.status===401&&token){
      token=null;sessionStorage.removeItem(tokenKey);sessionStorage.removeItem("donorin.id");sessionStorage.removeItem("donorin.peran");
      tampilanMasuk();
      const galat=new Error("Sesi berakhir, silakan masuk kembali");
      galat.status=401;
      tampilkanToast(galat.message,"gagal");
      throw galat;
    }
    throw new Error(d.pesan||"Permintaan gagal");
  }
  return d;
}
function tampilanMasuk(){
  tabAktif="Masuk";document.body.innerHTML=`<main class="login-sampul"><section class="login-kartu kaca" aria-labelledby="judulMasuk">
    <button id="tombolTemaMasuk" class="tombol-tema" type="button"></button>
    <div class="merek"><img class="logo" src="/ikon.svg" alt=""><b>Donor<span>In</span></b></div><p class="tagline">Setetes Darah, Sejuta Harapan.</p>
    <h1 id="judulMasuk" class="judul-halaman">Masuk ke DonorIn</h1><form id="formMasuk" class="grid-form">
      <div class="lapangan"><label for="id">ID pengguna</label><input id="id" name="id" required autocomplete="username" placeholder="STF-0001"></div>
      <div class="lapangan"><label for="password">Kata sandi</label><input id="password" name="password" required type="password" autocomplete="current-password"></div>
      <button class="tombol" type="submit" style="grid-column:1/-1">Masuk</button>
    </form><aside class="akun-demo" aria-labelledby="judulAkunDemo"><h2 id="judulAkunDemo">Akun demo</h2><p>Hanya untuk demo lokal. Gunakan tombol untuk mengisi ID dan kata sandi.</p><div id="daftarAkunDemo" class="akun-demo-daftar"></div></aside></section></main><div id="toast" class="toast" role="status"></div>`;
  perbaruiTombolTema($("#tombolTemaMasuk"));
  const akunDemo=[
    {label:"Admin",id:"STF-0001",password:"admin123"},
    {label:"Petugas Donor",id:"STF-0002",password:"petugas123"},
    {label:"Pendonor",id:"DNR-0001",password:"pendonor123"},
    {label:"Petugas RS",id:"STF-0003",password:"rs123"}
  ];
  $("#daftarAkunDemo").innerHTML=akunDemo.map((akun,indeks)=>
    `<div class="akun-demo-baris"><div><b>${amanHtml(akun.label)}</b><small>${amanHtml(akun.id)}</small></div><button class="tombol sekunder" type="button" data-isi-akun-demo="${indeks}">Isi otomatis</button></div>`
  ).join("");
  $$("[data-isi-akun-demo]").forEach(tombol=>tombol.onclick=event=>{
    const selesai=kunciAksi(event.currentTarget);if(!selesai)return;
    const akun=akunDemo[Number(event.currentTarget.dataset.isiAkunDemo)];
    if(akun){$("#id").value=akun.id;$("#password").value=akun.password;$("#password").focus()}
    selesai();
  });
  $("#formMasuk").onsubmit=async e=>{e.preventDefault();const selesai=kunciAksi(e.currentTarget);if(!selesai)return;try{const d=await panggil("/api/login",{method:"POST",body:JSON.stringify({id:$("#id").value,password:$("#password").value})});token=d.token;idPengguna=d.id;sessionStorage.setItem(tokenKey,token);sessionStorage.setItem("donorin.id",idPengguna);sessionStorage.setItem("donorin.peran",d.peran);nama=d.nama;peran=d.peran;menu=d.menu;mulaiAplikasi();tampilkanToast("Berhasil masuk")}catch(x){tampilkanToast(x.message,"gagal")}finally{selesai()}};
}
function mulaiAplikasi(){
  document.body.innerHTML=`<div class="blob satu"></div><div class="blob dua"></div><div class="blob tiga"></div><div class="lapisan">
    <nav class="tab-atas" aria-label="Navigasi utama">
      <div class="nav-kepala">
        <div class="merek"><img class="logo" src="/ikon.svg" alt=""><b>Donor<span>In</span></b></div>
        <div class="nav-aksi">
          <div class="profil-pengguna" aria-label="Profil pengguna">
            <span id="avatarPengguna" class="avatar-pengguna" aria-hidden="true">DI</span>
            <span class="profil-info"><b id="namaProfil"></b><small id="peranProfil"></small></span>
          </div>
          <button id="tombolTema" class="tombol-tema" type="button"></button>
          <button id="tombolKeluar" class="keluar">Keluar</button>
        </div>
      </div>
      <div id="tabDaftar" class="tab-daftar"></div>
    </nav>
    <section id="konten" aria-live="polite"></section></div><div id="toast" class="toast" role="status"></div>`;
  $("#namaProfil").textContent=nama;
  $("#peranProfil").textContent=peran.replaceAll("_"," ");
  $("#avatarPengguna").textContent=inisialNama(nama);
  const pilihan=menu.map(x=>x==="Dashboard"?"Dasbor":x==="Data Pendonor"&&peran==="PENDONOR"?"Profil & Jadwal Saya":x);
  for(const namaTab of pilihan){const b=document.createElement("button");b.className="tab-tombol";b.textContent=namaTab;b.onclick=()=>bukaTab(namaTab);$("#tabDaftar").append(b)}
  perbaruiTombolTema($("#tombolTema"));
  $("#tombolKeluar").onclick=()=>{sessionStorage.removeItem(tokenKey);sessionStorage.removeItem("donorin.peran");sessionStorage.removeItem("donorin.id");token=null;tampilanMasuk()};
  bukaTab(pilihan[0]||"Riwayat/Laporan");
}
async function bukaTab(namaTab,idPendonor=""){
  pengendaliTampilan.abort();pengendaliTampilan=new AbortController();
  tabAktif=namaTab;$$(".tab-tombol").forEach(b=>b.classList.toggle("aktif",b.textContent===namaTab));
  const tabKonten=namaTab==="Profil & Jadwal Saya"?"Data Pendonor":namaTab;
  const konten=$("#konten");konten.innerHTML=`<h1 class="judul-halaman">${namaTab}</h1><div class="kartu skeleton" aria-label="Memuat halaman"></div>`;
  try{if(tabKonten==="Dasbor")await layarDasbor();if(tabKonten==="Data Pendonor")await layarPendonor();if(tabKonten==="Jadwal Donor")await layarJadwalDonor();if(tabKonten==="Skrining dan Donasi")await layarSkrining(idPendonor);if(tabKonten==="Stok Darah")await layarStok();if(tabKonten==="Rumah Sakit")await layarRumahSakit();if(tabKonten==="Akun Staf")await layarStaf();if(tabKonten==="Antrean & Distribusi")await layarAntreanDistribusi();if(tabKonten==="Permintaan Rumah Sakit")await layarPermintaan();if(tabKonten==="Riwayat/Laporan")await layarRiwayat()}
  catch(e){if(e.name==="AbortError")return;tampilkanToast(e.message,"gagal");const pesan=document.createElement("div");pesan.className="kartu status-kritis";pesan.textContent=e.message;konten.replaceChildren(pesan)}
}
async function layarDasbor(){
  const d=await panggil("/api/dashboard");let kartu="";
  for(const g of Object.keys(d.rekap)){
    const prc=d.rekap[g].PRC||0,ffp=d.rekap[g].FFP||0;
    kartu+=`<article class="kartu kartu-stok"><h3>${amanHtml(labelGolongan(g))}</h3><div class="stok-baris"><div><span>${amanHtml(labelEnum("PRC"))}</span><strong class="${kelasStatusStok(prc)}">${amanHtml(prc)}</strong>${badgeStok(prc)}</div><div><span>${amanHtml(labelEnum("FFP"))}</span><strong class="${kelasStatusStok(ffp)}">${amanHtml(ffp)}</strong>${badgeStok(ffp)}</div></div></article>`;
  }
  $("#konten").innerHTML=`<h1 class="judul-halaman">Dasbor</h1><div class="kartu-grid">${kartu}</div><div class="grid-dua" style="margin-top:16px"><article class="kartu"><h2>Rekap Peringatan</h2><ul class="peringatan-daftar">${(d.alerts||[]).map(tampilanPeringatanStok).join("")||"<li>Belum ada peringatan stok.</li>"}</ul></article><article class="kartu"><h2>Mendekati Kedaluwarsa</h2><ul class="peringatan-daftar">${(d.mendekatiKedaluwarsa||[]).map(p=>`<li>${amanHtml(p.idKantong)} • ${amanHtml(labelGolongan(p.golonganDarah))} • Sisa ${amanHtml(p.sisaHari)} hari</li>`).join("")||"<li>Tidak ada kantong mendekati kedaluwarsa.</li>"}</ul></article></div>`;
}
async function layarPendonor(pendonorBaru=null){
  const d=await panggil("/api/donors");
  const tabel=`<article class="kartu"><div class="tabel-wrap"><table class="tabel"><thead><tr><th>ID</th><th>Nama</th><th>Golongan</th><th>Telepon</th><th>Jadwal</th></tr></thead><tbody>${d.pendonor.map(p=>`<tr><td data-label="ID">${amanHtml(p.id)}</td><td data-label="Nama">${amanHtml(p.nama)}</td><td data-label="Golongan">${amanHtml(labelGolongan(p.golonganDarah))}</td><td data-label="Telepon">${amanHtml(p.telepon)}</td><td data-label="Jadwal">${amanHtml(p.tanggalJadwal||"-")}</td></tr>`).join("")}</tbody></table></div></article>`;
  if(peran==="PENDONOR"){
    const p=d.pendonor[0];
    const tanggalJadwal=p.tanggalJadwal?new Intl.DateTimeFormat("id-ID",{dateStyle:"full"}).format(new Date(`${p.tanggalJadwal}T12:00:00`)):"";
    const jadwalAktif=Boolean(p.tanggalJadwal&&p.tanggalJadwal>=tanggalHariIni()&&["DIAJUKAN","DIKONFIRMASI"].includes(p.statusJadwal));
    const ringkasanJadwal=p.tanggalJadwal
      ?`<p><b>Tanggal donor:</b> ${amanHtml(tanggalJadwal)}</p><p><b>Status:</b> ${badgeStatus(p.statusJadwal)}</p>${p.catatanJadwal?`<p><b>Catatan petugas:</b> ${amanHtml(p.catatanJadwal)}</p>`:""}<p><b>Tempat donor:</b> DonorIn</p>`
      :"<p>Belum ada booking donor. Pilih tanggal yang diinginkan; petugas DonorIn akan mengonfirmasi jadwal dan detail lokasinya.</p>";
    const formJadwal=jadwalAktif?"":`<h2>Booking Donor</h2><p>Pilih tanggal yang diinginkan. Jadwal dan lokasi akan dikonfirmasi oleh petugas DonorIn.</p><form id="formJadwal" class="grid-form">${lapangan("tanggalJadwal","Tanggal yang diinginkan","date","","",{min:tanggalHariIni()})}<button class="tombol">Ajukan booking donor</button></form>`;
    const tombolBatal=jadwalAktif?'<button id="batalkanJadwal" class="tombol sekunder">Batalkan jadwal</button>':"";
    const panduan=p.tanggalJadwal?`<article class="kartu panduan-donor"><h2>Tahapan Donor di DonorIn Setelah Booking</h2><p>Tunggu konfirmasi petugas DonorIn mengenai jadwal dan lokasi sebelum berangkat.</p><ol class="langkah-donor"><li><span class="nomor-langkah">1</span><div><h3>Tunggu konfirmasi DonorIn</h3><p>Petugas akan memastikan jadwal serta memberi tahu lokasi dan waktu kedatangan.</p></div></li><li><span class="nomor-langkah">2</span><div><h3>Persiapkan diri</h3><p>Istirahat cukup, makan seperti biasa, minum air yang cukup, dan bawa identitas diri.</p></div></li><li><span class="nomor-langkah">3</span><div><h3>Datang ke lokasi DonorIn</h3><p>Datang sesuai waktu dan lokasi yang telah dikonfirmasi petugas, lalu lakukan registrasi.</p></div></li><li><span class="nomor-langkah">4</span><div><h3>Jalani pemeriksaan kesehatan</h3><p>Jawab pertanyaan petugas dengan jujur. Petugas akan menentukan kelayakan donor.</p></div></li><li><span class="nomor-langkah">5</span><div><h3>Donor jika dinyatakan layak</h3><p>Ikuti arahan petugas selama proses donor berlangsung.</p></div></li><li><span class="nomor-langkah">6</span><div><h3>Istirahat setelah donor</h3><p>Ikuti petunjuk perawatan. Segera beri tahu petugas jika merasa pusing atau tidak nyaman.</p></div></li></ol></article>`:"";
    $("#konten").innerHTML=`<h1 class="judul-halaman">Profil dan Jadwal Donor</h1><div class="grid-dua">${tabel}<article class="kartu"><h2>Jadwal dan Lokasi DonorIn</h2><div class="ringkasan-jadwal">${ringkasanJadwal}</div>${tombolBatal}${formJadwal}</article></div>${panduan}`;
    if(jadwalAktif)$("#batalkanJadwal").onclick=async event=>{const selesai=kunciAksi(event.currentTarget);if(!selesai)return;try{if(!await dialogKonfirmasi("Batalkan jadwal donor ini?"))return;await panggil(`/api/donors/${encodeURIComponent(p.id)}/schedule/cancel`,{method:"POST",body:"{}"});tampilkanToast("Jadwal donor dibatalkan");await layarPendonor()}catch(x){tampilkanToast(x.message,"gagal")}finally{selesai()}};
    if(jadwalAktif)return;
    siapkanKalender($("#formJadwal"));
    $("#formJadwal").onsubmit=async e=>{e.preventDefault();if(!$("#tanggalJadwal").value){tampilkanToast("Pilih tanggal booking terlebih dahulu","gagal");$("#tanggalJadwal-tampilan").focus();return}const selesai=kunciAksi(e.currentTarget);if(!selesai)return;try{await panggil(`/api/donors/${encodeURIComponent(p.id)}/schedule`,{method:"POST",body:JSON.stringify({tanggalJadwal:$("#tanggalJadwal").value})});tampilkanToast("Booking donor diajukan kepada DonorIn");await layarPendonor()}catch(x){tampilkanToast(x.message,"gagal")}finally{selesai()}};
    return;
  }
  const admin=peran==="ADMIN";
  const barisPendonor=d.pendonor.map(p=>`<tr data-cari-pendonor="${amanHtml(`${p.id} ${p.nama}`.toLowerCase())}"><td data-label="ID">${amanHtml(p.id)}</td><td data-label="Nama">${amanHtml(p.nama)}</td><td data-label="Golongan">${amanHtml(labelGolongan(p.golonganDarah))}</td><td data-label="Telepon">${amanHtml(p.telepon)}</td><td data-label="Donor terakhir">${amanHtml(p.tanggalDonorTerakhir||"-")}</td><td data-label="Jumlah donor">${amanHtml(p.jumlahDonor)}</td><td data-label="Tindakan"><div class="aksi"><button class="tombol" data-aksi-pendonor="skrining" data-id="${amanHtml(p.id)}">Skrining</button>${admin?`<button class="tombol sekunder" data-aksi-pendonor="edit" data-id="${amanHtml(p.id)}">Edit</button><button class="tombol sekunder" data-aksi-pendonor="hapus" data-id="${amanHtml(p.id)}">Hapus</button>`:""}</div></td></tr>`).join("");
  const kartuHasil=pendonorBaru?`<article class="kartu hasil-pendaftaran"><h2>Pendonor berhasil didaftarkan</h2><p><b>ID pendonor:</b> ${amanHtml(pendonorBaru.id)}</p><p><b>Kata sandi awal:</b> ${amanHtml(pendonorBaru.password)}</p><button id="mulaiSkriningPendonorBaru" class="tombol">Mulai skrining pendonor ini</button></article>`:"";
  $("#konten").innerHTML=`<h1 class="judul-halaman">Data Pendonor</h1>${kartuHasil}<div class="grid-dua"><article class="kartu"><div class="lapangan pencarian-pendonor"><label for="cariPendonor">Cari nama atau ID pendonor</label><input id="cariPendonor" type="search" placeholder="Nama atau DNR-0001"></div><div class="tabel-wrap"><table class="tabel"><thead><tr><th>ID</th><th>Nama</th><th>Golongan</th><th>Telepon</th><th>Donor terakhir</th><th>Jumlah donor</th><th>Tindakan</th></tr></thead><tbody>${barisPendonor||'<tr><td colspan="7">Belum ada data pendonor.</td></tr>'}</tbody></table><p id="pendonorTidakDitemukan" hidden>Tidak ada pendonor yang cocok.</p></div></article><article class="kartu"><h2>Daftarkan Pendonor</h2><form id="formPendonor" class="grid-form">${lapangan("nama","Nama","text","Nama Lengkap")}${lapangan("telepon","Telepon","tel","0812")}${lapangan("tanggalLahir","Tanggal lahir","date","","",{maks:tanggalHariIni()})}${lapangan("golonganDarah","Golongan darah","select","",golonganPilihan())}${lapangan("beratKg","Berat (kg)","number","45")}${lapangan("alamat","Alamat","text","Alamat")}<div class="lapangan"><label for="passwordAwal">Kata sandi awal (opsional)</label><input id="passwordAwal" name="password" type="password" autocomplete="new-password" placeholder="Kosongkan untuk pendonor123"></div><button class="tombol" style="grid-column:1/-1">Simpan Pendonor</button></form></article></div><div id="formEditPendonor"></div>`;
  if(pendonorBaru)$("#mulaiSkriningPendonorBaru").onclick=async event=>{const selesai=kunciAksi(event.currentTarget);if(!selesai)return;await bukaTab("Skrining dan Donasi",pendonorBaru.id);selesai()};
  $("#cariPendonor").addEventListener("input",()=>{
    const cari=$("#cariPendonor").value.trim().toLowerCase();let terlihat=0;
    $$("[data-cari-pendonor]").forEach(baris=>{const cocok=baris.dataset.cariPendonor.includes(cari);baris.hidden=!cocok;if(cocok)terlihat++});
    $("#pendonorTidakDitemukan").hidden=terlihat>0;
  });
  const pendonorPerId=new Map(d.pendonor.map(p=>[p.id,p]));
  $$("[data-aksi-pendonor]").forEach(tombol=>tombol.onclick=async event=>{
    const pemicu=event.currentTarget;
    const selesai=kunciAksi(pemicu);if(!selesai)return;
    const id=pemicu.dataset.id,aksi=pemicu.dataset.aksiPendonor,pendonor=pendonorPerId.get(id);
    try{
      if(aksi==="skrining"){await bukaTab("Skrining dan Donasi",id);return}
      if(aksi==="hapus"){
        if(!await dialogKonfirmasi(`Hapus data pendonor ${pendonor.nama}?`))return;
        await panggil(`/api/donors/${encodeURIComponent(id)}`,{method:"DELETE"});
        tampilkanToast("Data pendonor dihapus");await layarPendonor();return;
      }
      const wadah=$("#formEditPendonor");
      wadah.innerHTML=`<article class="kartu"><h2>Edit Pendonor ${amanHtml(pendonor.id)}</h2><form id="formEditPendonorData" class="grid-form"><div class="lapangan"><label for="editNama">Nama</label><input id="editNama" name="nama" value="${amanHtml(pendonor.nama)}" required></div><div class="lapangan"><label for="editTelepon">Telepon</label><input id="editTelepon" name="telepon" value="${amanHtml(pendonor.telepon)}" required></div><div class="lapangan"><label for="editGolonganDarah">Golongan darah</label><select id="editGolonganDarah" name="golonganDarah">${golonganPilihan(pendonor.golonganDarah)}</select></div><div class="lapangan"><label for="editBeratKg">Berat (kg)</label><input id="editBeratKg" name="beratKg" type="number" min="0.1" max="300" step="any" value="${amanHtml(pendonor.beratKg)}" required></div><div class="lapangan"><label for="editAlamat">Alamat</label><input id="editAlamat" name="alamat" value="${amanHtml(pendonor.alamat)}" required></div><div class="aksi" style="align-self:end"><button class="tombol">Simpan perubahan</button><button id="batalEditPendonor" class="tombol sekunder" type="button">Batal</button></div></form></article>`;
      $("#batalEditPendonor").onclick=()=>wadah.replaceChildren();
      $("#formEditPendonorData").onsubmit=async e=>{
        e.preventDefault();const selesaiEdit=kunciAksi(e.currentTarget);if(!selesaiEdit)return;
        try{const data=Object.fromEntries(new FormData(e.currentTarget).entries());await panggil(`/api/donors/${encodeURIComponent(id)}`,{method:"PUT",body:JSON.stringify(data)});tampilkanToast("Data pendonor diperbarui");await layarPendonor()}
        catch(x){tampilkanToast(x.message,"gagal")}finally{selesaiEdit()}
      };
      wadah.scrollIntoView({behavior:"smooth",block:"start"});
    }catch(x){tampilkanToast(x.message,"gagal")}finally{selesai()}
  });
  siapkanKalender($("#formPendonor"));
  $("#formPendonor").onsubmit=async e=>{e.preventDefault();if(!$("#tanggalLahir").value){tampilkanToast("Pilih tanggal lahir terlebih dahulu","gagal");$("#tanggalLahir-tampilan").focus();return}const selesai=kunciAksi(e.currentTarget);if(!selesai)return;const b=Object.fromEntries(new FormData(e.target).entries());b.password=String(b.password||"").trim()||"pendonor123";try{const p=await panggil("/api/donors",{method:"POST",body:JSON.stringify(b)});tampilkanToast("Pendonor berhasil ditambahkan");await layarPendonor({id:p.id,password:b.password})}catch(x){tampilkanToast(x.message,"gagal")}finally{selesai()}};
}
async function layarJadwalDonor(){
  const d=await panggil("/api/schedules");
  const baris=(d.jadwal||[]).map(p=>{
    const diajukan=p.statusJadwal==="DIAJUKAN";
    const catatan=diajukan
      ?`<textarea data-catatan-jadwal aria-label="Catatan untuk ${amanHtml(p.nama)}" placeholder="Catatan (opsional)">${amanHtml(p.catatanJadwal||"")}</textarea>`
      :amanHtml(p.catatanJadwal||"-");
    const tindakan=diajukan
      ?`<div class="aksi"><button class="tombol" data-jadwal-aksi="confirm" data-id="${amanHtml(p.id)}">Konfirmasi</button><button class="tombol sekunder" data-jadwal-aksi="reject" data-id="${amanHtml(p.id)}">Tolak</button></div>`
      :"-";
    return `<tr><td data-label="Pendonor">${amanHtml(p.nama)}<br>${amanHtml(p.id)}</td><td data-label="Tanggal">${amanHtml(p.tanggalJadwal||"-")}</td><td data-label="Status">${badgeStatus(p.statusJadwal)}</td><td data-label="Catatan">${catatan}</td><td data-label="Tindakan">${tindakan}</td></tr>`;
  }).join("");
  $("#konten").innerHTML=`<h1 class="judul-halaman">Jadwal Donor</h1><article class="kartu"><div class="tabel-wrap"><table class="tabel"><thead><tr><th>Pendonor</th><th>Tanggal</th><th>Status</th><th>Catatan</th><th>Tindakan</th></tr></thead><tbody>${baris||'<tr><td colspan="5">Belum ada jadwal yang diajukan atau dikonfirmasi.</td></tr>'}</tbody></table></div></article>`;
  $$("[data-jadwal-aksi]").forEach(tombol=>tombol.onclick=async event=>{
    const pemicu=event.currentTarget;
    const selesai=kunciAksi(pemicu);if(!selesai)return;
    const aksi=pemicu.dataset.jadwalAksi;
    const id=pemicu.dataset.id;
    const catatan=$("[data-catatan-jadwal]",pemicu.closest("tr")).value.trim();
    try{
      if(!await dialogKonfirmasi(aksi==="confirm"?"Konfirmasi jadwal donor ini?":"Tolak pengajuan jadwal donor ini?"))return;
      await panggil(`/api/schedules/${encodeURIComponent(id)}/${aksi}`,{method:"POST",body:JSON.stringify({catatan})});
      tampilkanToast(aksi==="confirm"?"Jadwal donor dikonfirmasi":"Pengajuan jadwal ditolak");
      await layarJadwalDonor();
    }catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}
  });
}
async function layarSkrining(idPendonorDipilih=""){
  const dataPendonor=await panggil("/api/donors");
  const pendonor=dataPendonor.pendonor||[];
  const opsiPendonor=pendonor.map(p=>`<option value="${amanHtml(p.id)}">${amanHtml(p.id)} • ${amanHtml(p.nama)}</option>`).join("");
  $("#konten").innerHTML=`<h1 class="judul-halaman">Skrining dan Donasi</h1><div class="grid-dua grid-penuh"><article class="kartu"><h2>Pemeriksaan</h2><form id="formSkrining" class="grid-form"><div class="lapangan" style="grid-column:1/-1"><label for="cariPendonorSkrining">Cari pendonor (nama atau ID)</label><input id="cariPendonorSkrining" type="search" placeholder="Nama atau DNR-0001"><label for="pendonorId">Pendonor</label><select id="pendonorId" name="pendonorId" required><option value="">Pilih pendonor</option>${opsiPendonor}</select></div>${lapangan("beratKg","Berat (kg)","number","45")}${lapangan("hemoglobin","Hemoglobin (g/dL)","number","12.5")}${lapangan("sistolik","Sistolik (mmHg)","number","120")}${lapangan("diastolik","Diastolik (mmHg)","number","80")}${pilihanYaTidak("punyaPenyakitMenular","Penyakit menular")}${pilihanYaTidak("sedangSakit","Sedang sakit")}${pilihanYaTidak("hamilAtauMenyusui","Hamil atau menyusui")}<p class="teks-bantu" style="grid-column:1/-1">Rentang layak: Hb 12,5-17,0 g/dL; sistolik 90-160 mmHg; diastolik 60-100 mmHg; berat minimal 45 kg.</p><div id="infoPendonorSkrining" class="ringkasan-jadwal" style="grid-column:1/-1">Pilih pendonor untuk melihat informasi profil dan interval donor.</div><button class="tombol" style="grid-column:1/-1">Evaluasi kelayakan</button></form><div id="hasilSkrining" aria-live="polite"></div></article></div>`;
  const pemilih=$("#pendonorId");
  const cari=$("#cariPendonorSkrining");
  const berat=$("#beratKg");
  const info=$("#infoPendonorSkrining");
  const daftarPerId=new Map(pendonor.map(p=>[p.id,p]));
  if(daftarPerId.has(idPendonorDipilih))pemilih.value=idPendonorDipilih;
  function perbaruiInfoPendonor(){
    const p=daftarPerId.get(pemilih.value);
    if(!p){berat.value="";info.textContent="Pilih pendonor untuk melihat informasi profil dan interval donor.";return}
    berat.value=p.beratKg;
    const donorTerakhir=p.tanggalDonorTerakhir?amanHtml(p.tanggalDonorTerakhir):"Belum pernah donor";
    const interval=p.interval56Terpenuhi?"Terpenuhi":"Belum terpenuhi";
    info.innerHTML=`<b>${amanHtml(p.nama)} (${amanHtml(p.id)})</b><br>Golongan darah: ${amanHtml(labelGolongan(p.golonganDarah))}<br>Donor terakhir: ${donorTerakhir}<br>Interval 56 hari: ${amanHtml(interval)}`;
  }
  function saringPendonor(){
    const teksCari=cari.value.trim().toLowerCase();
    const pilihanSebelumnya=pemilih.value;
    const cocok=pendonor.filter(p=>`${p.id} ${p.nama}`.toLowerCase().includes(teksCari));
    pemilih.innerHTML=`<option value="">${cocok.length?"Pilih pendonor":"Pendonor tidak ditemukan"}</option>${cocok.map(p=>`<option value="${amanHtml(p.id)}">${amanHtml(p.id)} • ${amanHtml(p.nama)}</option>`).join("")}`;
    if(cocok.some(p=>p.id===pilihanSebelumnya))pemilih.value=pilihanSebelumnya;
    perbaruiInfoPendonor();
  }
  cari.addEventListener("input",saringPendonor);
  pemilih.addEventListener("change",perbaruiInfoPendonor);
  perbaruiInfoPendonor();
  $("#formSkrining").onsubmit=async e=>{
    e.preventDefault();
    const selesai=kunciAksi(e.currentTarget);if(!selesai)return;
    const b=Object.fromEntries(new FormData(e.target).entries());
    b.punyaPenyakitMenular=b.punyaPenyakitMenular==="ya";
    b.sedangSakit=b.sedangSakit==="ya";
    b.hamilAtauMenyusui=b.hamilAtauMenyusui==="ya";
    try{
      const d=await panggil("/api/screening",{method:"POST",body:JSON.stringify(b)});
      const hasil=$("#hasilSkrining");
      if(!d.layak){      hasil.innerHTML=`<article class="kartu status-kritis" style="margin-top:12px"><b>Belum layak donor</b><p>${amanHtml(d.pesan)}</p></article>`;return}
      hasil.innerHTML=`<article class="kartu" style="margin-top:12px"><b class="status-aman">Lolos skrining awal</b><p>${amanHtml(d.pesan)}</p><p>Donasi baru dicatat setelah Anda menekan tombol berikut.</p><button id="catatDonasi" class="tombol">Konfirmasi dan catat donasi</button></article>`;
      $("#catatDonasi").onclick=async event=>{
        const selesaiDonasi=kunciAksi(event.currentTarget);if(!selesaiDonasi)return;
        try{const dicatat=await panggil("/api/donations",{method:"POST",body:JSON.stringify(b)});if(dicatat.layak===false){hasil.innerHTML=`<article class="kartu status-kritis"><b>Donasi tidak dicatat</b><p>${amanHtml(dicatat.pesan)}</p></article>`;tampilkanToast(dicatat.pesan,"gagal");return}hasil.innerHTML=`<article class="kartu status-aman"><b>Donasi berhasil dicatat</b><p>${amanHtml(dicatat.pesan)} • ${amanHtml(dicatat.idSesi)}</p></article>`;tampilkanToast(dicatat.pesan)}
        catch(x){tampilkanToast(x.message,"gagal")}
        finally{selesaiDonasi()}
      };
    }catch(x){if(x.name==="AbortError")return;tampilkanToast(x.message,"gagal");const pesan=document.createElement("div");pesan.className="kartu status-kritis";pesan.style.marginTop="12px";pesan.textContent=x.message;$("#hasilSkrining").replaceChildren(pesan)}
    finally{selesai()}
  };
}
async function layarStok(){
  const d=await panggil("/api/stock");
  const statusKantong=["TERSEDIA","DICADANGKAN","TERDISTRIBUSI","KEDALUWARSA","DIBUANG"];
  const produk=d.produk||[];
  const jumlahPerStatus=new Map(statusKantong.map(status=>[status,0]));
  for(const p of produk)jumlahPerStatus.set(p.status,(jumlahPerStatus.get(p.status)||0)+1);
  const ringkasan=statusKantong.map(status=>
    `<div class="ringkasan-stok-item">${badgeStatus(status)}<strong>${amanHtml(jumlahPerStatus.get(status))}</strong></div>`
  ).join("");
  const ukuranHalaman=50;
  let halaman=0,pewaktuPencarian,produkTersaring=[];
  $("#konten").innerHTML=`<h1 class="judul-halaman">Stok Darah</h1><div class="aksi" style="margin-bottom:12px"><button id="ekspor" class="tombol">Ekspor CSV</button><button id="buang" class="tombol sekunder">Buang Kantong Kedaluwarsa</button></div><article class="kartu"><div class="filter-stok"><div class="lapangan"><label for="cariKantong">Cari ID kantong</label><input id="cariKantong" type="search" placeholder="BAG-0001"></div><div class="lapangan"><label for="filterGolongan">Golongan darah</label><select id="filterGolongan"><option value="">Semua golongan</option>${golonganPilihan()}</select></div><div class="lapangan"><label for="filterJenis">Jenis produk</label><select id="filterJenis"><option value="">Semua jenis</option><option value="PRC">${amanHtml(labelEnum("PRC"))}</option><option value="FFP">${amanHtml(labelEnum("FFP"))}</option></select></div><div class="lapangan"><label for="filterStatus">Status kantong</label><select id="filterStatus"><option value="TERSEDIA" selected>${amanHtml(labelEnum("TERSEDIA"))}</option><option value="">Semua status</option>${statusKantong.slice(1).map(status=>`<option value="${amanHtml(status)}">${amanHtml(labelEnum(status))}</option>`).join("")}</select></div></div><section class="ringkasan-stok"><h2>Jumlah kantong berdasarkan status</h2><div class="ringkasan-stok-grid">${ringkasan}</div></section><div class="tabel-wrap"><table class="tabel"><thead><tr><th>ID Kantong</th><th>Golongan</th><th>Jenis</th><th>Kedaluwarsa</th><th>Status</th></tr></thead><tbody id="barisStok"></tbody></table><p id="stokKosong" hidden>Tidak ada kantong yang sesuai dengan filter.</p></div><nav id="navigasiStok" class="navigasi-stok" aria-label="Navigasi halaman stok"><button id="stokSebelumnya" class="tombol sekunder" type="button">Sebelumnya</button><span id="halamanStok" aria-live="polite"></span><button id="stokBerikutnya" class="tombol sekunder" type="button">Berikutnya</button></nav></article>`;
  const badanTabel=$("#barisStok");
  const renderHalamanStok=()=>{
    const cari=$("#cariKantong").value.trim().toLowerCase();
    const golongan=$("#filterGolongan").value,jenis=$("#filterJenis").value,status=$("#filterStatus").value;
    produkTersaring=produk.filter(p=>
      p.idKantong.toLowerCase().includes(cari)&&(!golongan||p.golonganDarah===golongan)&&
      (!jenis||p.jenisProduk===jenis)&&(!status||p.status===status)
    );
    const jumlahHalaman=Math.max(1,Math.ceil(produkTersaring.length/ukuranHalaman));
    halaman=Math.min(halaman,jumlahHalaman-1);
    const baris=produkTersaring.slice(halaman*ukuranHalaman,(halaman+1)*ukuranHalaman).map(p=>
      `<tr><td data-label="ID">${amanHtml(p.idKantong)}</td><td data-label="Golongan">${amanHtml(labelGolongan(p.golonganDarah))}</td><td data-label="Jenis">${amanHtml(labelEnum(p.jenisProduk))}</td><td data-label="Kedaluwarsa">${amanHtml(p.tanggalKedaluwarsa)}</td><td data-label="Status">${badgeStatus(p.status)}</td></tr>`
    ).join("");
    badanTabel.innerHTML=baris;
    $("#stokKosong").hidden=produkTersaring.length>0;
    $("#navigasiStok").hidden=produkTersaring.length<=ukuranHalaman;
    $("#halamanStok").textContent=`Halaman ${halaman+1} dari ${jumlahHalaman} • ${produkTersaring.length} kantong`;
    $("#stokSebelumnya").disabled=halaman===0;
    $("#stokBerikutnya").disabled=halaman+1>=jumlahHalaman;
  };
  $("#cariKantong").addEventListener("input",()=>{
    clearTimeout(pewaktuPencarian);
    pewaktuPencarian=setTimeout(()=>{
      if(!document.contains(badanTabel))return;
      halaman=0;renderHalamanStok();
    },120);
  });
  ["#filterGolongan","#filterJenis","#filterStatus"].forEach(pemilih=>
    $(pemilih).addEventListener("change",()=>{halaman=0;renderHalamanStok()})
  );
  $("#stokSebelumnya").onclick=()=>{if(halaman>0){halaman--;renderHalamanStok()}};
  $("#stokBerikutnya").onclick=()=>{
    if((halaman+1)*ukuranHalaman<produkTersaring.length){halaman++;renderHalamanStok()}
  };
  renderHalamanStok();
  $("#ekspor").onclick=async event=>{const selesai=kunciAksi(event.currentTarget);if(!selesai)return;try{const d=await panggil("/api/stock/export");const blob=new Blob([d.unduhan],{type:"text/csv;charset=utf-8"});const url=URL.createObjectURL(blob);const a=document.createElement("a");a.href=url;a.download="rekap-stok.csv";a.click();setTimeout(()=>URL.revokeObjectURL(url),1000)}catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}};
  $("#buang").onclick=async event=>{const selesai=kunciAksi(event.currentTarget);if(!selesai)return;try{const konfirmasi=await dialogKonfirmasi("Buang seluruh kantong kedaluwarsa?");if(!konfirmasi)return;const d=await panggil("/api/stock/discard-expired",{method:"POST",body:"{}"});tampilkanToast(d.pesan);layarStok()}catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}};
}
async function layarRumahSakit(){
  const data=await panggil("/api/hospitals");
  const baris=(data.rumahSakit||[]).map(r=>`<tr><td data-label="ID">${amanHtml(r.idRumahSakit)}</td><td data-label="Nama">${amanHtml(r.nama)}</td><td data-label="Alamat">${amanHtml(r.alamat)}</td><td data-label="Telepon">${amanHtml(r.telepon)}</td><td data-label="Tindakan"><div class="aksi"><button class="tombol sekunder" data-edit-rumah-sakit="${amanHtml(r.idRumahSakit)}">Edit</button><button class="tombol sekunder" data-hapus-rumah-sakit="${amanHtml(r.idRumahSakit)}">Hapus</button></div></td></tr>`).join("");
  $("#konten").innerHTML=`<h1 class="judul-halaman">Rumah Sakit</h1><div class="grid-dua"><article class="kartu"><h2>Daftar Rumah Sakit</h2><div class="tabel-wrap"><table class="tabel"><thead><tr><th>ID</th><th>Nama</th><th>Alamat</th><th>Telepon</th><th>Tindakan</th></tr></thead><tbody>${baris||'<tr><td colspan="5">Belum ada data rumah sakit.</td></tr>'}</tbody></table></div></article><article class="kartu"><h2 id="judulFormRumahSakit">Tambah Rumah Sakit</h2><form id="formRumahSakit" class="grid-form"><input id="idRumahSakit" name="idRumahSakit" type="hidden">${lapangan("nama","Nama","text","Nama rumah sakit")}${lapangan("alamat","Alamat","text","Alamat")}${lapangan("telepon","Telepon","tel","022...")}<div class="aksi" style="grid-column:1/-1"><button class="tombol">Simpan</button><button id="batalEditRumahSakit" class="tombol sekunder" type="button" hidden>Batal edit</button></div></form></article></div>`;
  const form=$("#formRumahSakit");
  const resetForm=()=>{
    form.reset();$("#idRumahSakit").value="";
    $("#judulFormRumahSakit").textContent="Tambah Rumah Sakit";
    $("#batalEditRumahSakit").hidden=true;
  };
  $("#batalEditRumahSakit").onclick=resetForm;
  $$("[data-edit-rumah-sakit]").forEach(tombol=>tombol.onclick=event=>{
    const selesai=kunciAksi(event.currentTarget);if(!selesai)return;
    const rumah=(data.rumahSakit||[]).find(item=>item.idRumahSakit===event.currentTarget.dataset.editRumahSakit);
    if(!rumah){selesai();return}
    $("#idRumahSakit").value=rumah.idRumahSakit;
    $("#nama").value=rumah.nama;
    $("#alamat").value=rumah.alamat;
    $("#telepon").value=rumah.telepon;
    $("#judulFormRumahSakit").textContent=`Edit Rumah Sakit ${rumah.idRumahSakit}`;
    $("#batalEditRumahSakit").hidden=false;
    selesai();
  });
  $$("[data-hapus-rumah-sakit]").forEach(tombol=>tombol.onclick=async event=>{
    const pemicu=event.currentTarget,selesai=kunciAksi(pemicu);if(!selesai)return;
    const rumah=(data.rumahSakit||[]).find(item=>item.idRumahSakit===pemicu.dataset.hapusRumahSakit);
    try{
      if(!rumah||!await dialogKonfirmasi(`Hapus rumah sakit ${rumah.nama}?`))return;
      await panggil(`/api/hospitals/${encodeURIComponent(rumah.idRumahSakit)}`,{method:"DELETE"});
      tampilkanToast("Data rumah sakit dihapus");await layarRumahSakit();
    }catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}
  });
  form.onsubmit=async event=>{
    event.preventDefault();const selesai=kunciAksi(event.currentTarget);if(!selesai)return;
    const dataForm=Object.fromEntries(new FormData(form).entries());
    const id=dataForm.idRumahSakit;delete dataForm.idRumahSakit;
    try{
      const respons=await panggil(id?`/api/hospitals/${encodeURIComponent(id)}`:"/api/hospitals",{
        method:id?"PUT":"POST",body:JSON.stringify(dataForm)
      });
      tampilkanToast(respons.pesan||"Data rumah sakit tersimpan");resetForm();await layarRumahSakit();
    }catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}
  };
}
async function layarStaf(){
  const [dataStaf,dataRumahSakit]=await Promise.all([panggil("/api/staff"),panggil("/api/hospitals")]);
  const rumahSakit=dataRumahSakit.rumahSakit||[];
  const rumahSakitPerId=new Map(rumahSakit.map(r=>[r.idRumahSakit,r.nama]));
  const labelPeran={ADMIN:"Admin",PETUGAS_DONOR:"Petugas Donor",PETUGAS_RS:"Petugas RS"};
  const baris=(dataStaf.staf||[]).map(s=>`<tr><td data-label="ID">${amanHtml(s.idStaf)}</td><td data-label="Nama">${amanHtml(s.nama)}</td><td data-label="Telepon">${amanHtml(s.telepon)}</td><td data-label="Tanggal lahir">${amanHtml(s.tanggalLahir)}</td><td data-label="Peran">${amanHtml(labelPeran[s.peran]||s.peran)}</td><td data-label="Rumah sakit">${amanHtml(rumahSakitPerId.get(s.idRumahSakit)||"-")}</td><td data-label="Tindakan"><button class="tombol sekunder" data-edit-staf="${amanHtml(s.idStaf)}">Edit / Reset Kata Sandi</button></td></tr>`).join("");
  const pilihanRumahSakit='<option value="">Pilih rumah sakit</option>'+rumahSakit.map(r=>`<option value="${amanHtml(r.idRumahSakit)}">${amanHtml(r.nama)}</option>`).join("");
  $("#konten").innerHTML=`<h1 class="judul-halaman">Akun Staf</h1><div class="grid-dua"><article class="kartu"><h2>Daftar Staf</h2><div class="tabel-wrap"><table class="tabel"><thead><tr><th>ID</th><th>Nama</th><th>Telepon</th><th>Tanggal lahir</th><th>Peran</th><th>Rumah sakit</th><th>Tindakan</th></tr></thead><tbody>${baris||'<tr><td colspan="7">Belum ada akun staf.</td></tr>'}</tbody></table></div></article><article class="kartu"><h2 id="judulFormStaf">Buat Akun Staf</h2><form id="formStaf" class="grid-form"><input id="idStaf" type="hidden"><div class="lapangan"><label for="namaStaf">Nama</label><input id="namaStaf" name="nama" required minlength="2"></div><div class="lapangan"><label for="teleponStaf">Telepon</label><input id="teleponStaf" name="telepon" type="tel" required placeholder="0812..."></div>${lapangan("tanggalLahir","Tanggal lahir","date","","",{maks:tanggalHariIni()})}${lapangan("peran","Peran","select","",'<option value="ADMIN">Admin</option><option value="PETUGAS_DONOR">Petugas Donor</option><option value="PETUGAS_RS">Petugas RS</option>')}${lapangan("idRumahSakit","Rumah sakit","select","",pilihanRumahSakit)}<div class="lapangan"><label id="labelKataSandiStaf" for="kataSandiStaf">Kata sandi awal</label><input id="kataSandiStaf" name="password" type="password" autocomplete="new-password" required></div><div class="aksi" style="grid-column:1/-1"><button class="tombol">Simpan Akun</button><button id="batalEditStaf" class="tombol sekunder" type="button" hidden>Batal edit</button></div></form></article></div>`;
  const form=$("#formStaf");
  const tanggalInput=$("#tanggalLahir");
  siapkanKalender(form);
  const bidangRumahSakit=$("#idRumahSakit").closest(".lapangan");
  const ubahTampilanRumahSakit=()=>{
    const wajib=$("#peran").value==="PETUGAS_RS";
    bidangRumahSakit.hidden=!wajib;$("#idRumahSakit").required=wajib;
  };
  $("#peran").addEventListener("change",ubahTampilanRumahSakit);
  const resetForm=()=>{
    form.reset();$("#idStaf").value="";
    $("#judulFormStaf").textContent="Buat Akun Staf";
    $("#labelKataSandiStaf").textContent="Kata sandi awal";
    $("#kataSandiStaf").required=true;
    $("#batalEditStaf").hidden=true;
    ubahTampilanRumahSakit();
  };
  $("#batalEditStaf").onclick=resetForm;
  $$("[data-edit-staf]").forEach(tombol=>tombol.onclick=event=>{
    const selesai=kunciAksi(event.currentTarget);if(!selesai)return;
    const staf=(dataStaf.staf||[]).find(item=>item.idStaf===event.currentTarget.dataset.editStaf);
    if(!staf){selesai();return}
    $("#idStaf").value=staf.idStaf;
    $("#namaStaf").value=staf.nama;
    $("#teleponStaf").value=staf.telepon;
    tanggalInput.value=staf.tanggalLahir;
    $("#tanggalLahir-tampilan").value=new Intl.DateTimeFormat("id-ID",{day:"numeric",month:"long",year:"numeric"}).format(new Date(`${staf.tanggalLahir}T12:00:00`));
    $("#peran").value=staf.peran;
    $("#idRumahSakit").value=staf.idRumahSakit||"";
    $("#kataSandiStaf").value="";
    $("#kataSandiStaf").required=false;
    $("#labelKataSandiStaf").textContent="Kata sandi baru (opsional)";
    $("#judulFormStaf").textContent=`Edit Akun ${staf.idStaf}`;
    $("#batalEditStaf").hidden=false;ubahTampilanRumahSakit();
    selesai();
  });
  form.onsubmit=async event=>{
    event.preventDefault();
    if(!tanggalInput.value){tampilkanToast("Pilih tanggal lahir staf","gagal");$("#tanggalLahir-tampilan").focus();return}
    const selesai=kunciAksi(form);if(!selesai)return;
    const dataForm=Object.fromEntries(new FormData(form).entries());
    const id=$("#idStaf").value;
    if(dataForm.peran!=="PETUGAS_RS")delete dataForm.idRumahSakit;
    if(id&&!dataForm.password)delete dataForm.password;
    try{
      await panggil(id?`/api/staff/${encodeURIComponent(id)}`:"/api/staff",{
        method:id?"PUT":"POST",body:JSON.stringify(dataForm)
      });
      tampilkanToast(id?"Data staf diperbarui":"Akun staf berhasil dibuat");
      resetForm();await layarStaf();
    }catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}
  };
  ubahTampilanRumahSakit();
}
async function layarPermintaan(){
  const [antrean,d]=await Promise.all([panggil("/api/requests/queue"),panggil("/api/requests")]);
  const posisi=new Map(antrean.antrean.map(r=>[r.idPermintaan,r]));
  const permintaanSaya=d.permintaan.map(r=>{
    const urutan=posisi.get(r.idPermintaan);
    const posisiTeks=urutan?`#${urutan.posisiAntrean} dari ${urutan.totalAntrean}`:r.status==="DITOLAK"?"Ditolak":r.status==="TERPENUHI"?"Selesai":"Tidak dalam antrean";
    const alasan=r.status==="DITOLAK"&&r.alasanPenolakan?`<br>Alasan penolakan: ${amanHtml(r.alasanPenolakan)}`:"";
    return `<p><b>${amanHtml(r.idPermintaan)}</b> • ${amanHtml(labelGolongan(r.golonganDarah))} ${amanHtml(labelEnum(r.jenisProduk))}<br>${amanHtml(r.jumlahTerpenuhi)}/${amanHtml(r.jumlah)} terpenuhi • ${badgeStatus(r.status)}${alasan}</p>`;
  }).join("")||"<p>Belum ada permintaan.</p>";
  const posisiSaya=d.permintaan.map(r=>{
    const urutan=posisi.get(r.idPermintaan);
    const posisiTeks=urutan?`#${urutan.posisiAntrean} dari ${urutan.totalAntrean}`:r.status==="DITOLAK"?"Ditolak":r.status==="TERPENUHI"?"Selesai":"Tidak dalam antrean";
    const alasan=r.status==="DITOLAK"&&r.alasanPenolakan?`<br>Alasan penolakan: ${amanHtml(r.alasanPenolakan)}`:"";
    return `<p><b>${amanHtml(r.idPermintaan)}</b> • Posisi: ${amanHtml(posisiTeks)}<br>Status: ${badgeStatus(r.status)}${alasan}</p>`;
  }).join("")||"<p>Belum ada permintaan dalam antrean.</p>";
  $("#konten").innerHTML=`<h1 class="judul-halaman">Permintaan Rumah Sakit</h1><div class="grid-dua"><article class="kartu"><h2>Ajukan Permintaan</h2><form id="formPermintaan" class="grid-form">${lapangan("golonganDarah","Golongan darah","select","",golonganPilihan())}${lapangan("jenisProduk","Jenis produk","select","",`<option value="PRC">${amanHtml(labelEnum("PRC"))}</option><option value="FFP">${amanHtml(labelEnum("FFP"))}</option>`)}${lapangan("jumlah","Jumlah kantong","number","1")}${lapangan("prioritas","Prioritas","select","",`<option value="BIASA">${amanHtml(labelEnum("BIASA"))}</option><option value="DARURAT">${amanHtml(labelEnum("DARURAT"))}</option><option value="KRITIS">${amanHtml(labelEnum("KRITIS"))}</option>`)}${lapangan("catatanKlinis","Catatan klinis","text","Kebutuhan pasien")}<button class="tombol" style="grid-column:1/-1">Ajukan Permintaan</button></form></article><article class="kartu"><h2>Permintaan Rumah Sakit Saya</h2>${permintaanSaya}</article><article class="kartu"><h2>Posisi Antrean Saya</h2>${posisiSaya}</article></div>`;
  $("#formPermintaan").onsubmit=async e=>{e.preventDefault();const selesai=kunciAksi(e.currentTarget);if(!selesai)return;const b=Object.fromEntries(new FormData(e.target).entries());b.jumlah=Number(b.jumlah);try{await panggil("/api/requests",{method:"POST",body:JSON.stringify(b)});tampilkanToast("Permintaan masuk antrean");layarPermintaan()}catch(x){tampilkanToast(x.message,"gagal")}finally{selesai()}};
}
async function layarAntreanDistribusi(hasilProses=null){
  const [dataAntrean,dataStok]=await Promise.all([panggil("/api/requests/queue"),panggil("/api/stock")]);
  const antrean=dataAntrean.antrean||[];
  const kartuHasil=hasilProses?`<article class="kartu hasil-distribusi"><h2>Ringkasan distribusi</h2><p>Permintaan <b>${amanHtml(hasilProses.idPermintaan)}</b>: ${amanHtml(hasilProses.jumlahDialokasikan)} kantong dialokasikan.</p><p>ID kantong: ${hasilProses.idKantong.map(amanHtml).join(", ")||"-"}</p><p>Terpenuhi ${amanHtml(hasilProses.jumlahTerpenuhi)} dari ${amanHtml(hasilProses.jumlah)}; sisa kebutuhan ${amanHtml(Math.max(0,hasilProses.jumlah-hasilProses.jumlahTerpenuhi))} kantong.</p><p>Status: ${badgeStatus(hasilProses.status)}</p></article>`:"";
  const baris=antrean.map(r=>{
    const tersedia=jumlahStokKompatibel(r,dataStok.produk||[]);
    const sisa=r.jumlah-r.jumlahTerpenuhi;
    const kurang=tersedia<sisa;
    const statusStok=kurang
      ?`<span class="badge status-kritis">Stok kurang: ${amanHtml(tersedia)}/${amanHtml(sisa)} kantong kompatibel</span>`
      :`<span class="badge status-aman">Stok tersedia: ${amanHtml(tersedia)}/${amanHtml(sisa)} kantong kompatibel</span>`;
    return `<tr><td data-label="#">${amanHtml(r.posisiAntrean)}</td><td data-label="Prioritas">${badgePrioritas(r.prioritas)}</td><td data-label="ID">${amanHtml(r.idPermintaan)}</td><td data-label="Rumah sakit">${amanHtml(r.rumahSakit)}</td><td data-label="Golongan">${amanHtml(labelGolongan(r.golonganDarah))}</td><td data-label="Jenis">${amanHtml(labelEnum(r.jenisProduk))}</td><td data-label="Terpenuhi/Jumlah">${amanHtml(r.jumlahTerpenuhi)}/${amanHtml(r.jumlah)}</td><td data-label="Status">${badgeStatus(r.status)}</td><td data-label="Stok">${statusStok}</td><td data-label="Tindakan"><div class="aksi"><button class="tombol" data-proses-permintaan="${amanHtml(r.idPermintaan)}">Proses</button><button class="tombol sekunder" data-tolak-permintaan="${amanHtml(r.idPermintaan)}">Tolak</button></div></td></tr>`;
  }).join("");
  const teratas=antrean.length>0;
  $("#konten").innerHTML=`<h1 class="judul-halaman">Antrean &amp; Distribusi</h1>${kartuHasil}<article class="kartu"><div class="aksi aksi-antrean"><h2>Antrean permintaan</h2><button id="prosesTeratas" class="tombol" ${teratas?"":"disabled"}>Proses teratas</button></div><div class="tabel-wrap"><table class="tabel"><thead><tr><th>Posisi (#)</th><th>Prioritas</th><th>ID</th><th>Rumah sakit</th><th>Golongan</th><th>Jenis</th><th>Terpenuhi/Jumlah</th><th>Status</th><th>Ketersediaan stok</th><th>Tindakan</th></tr></thead><tbody>${baris||'<tr><td colspan="10">Belum ada permintaan dalam antrean.</td></tr>'}</tbody></table></div></article>`;
  async function prosesTombol(tombol,idPermintaan=null){
    const selesai=kunciAksi(tombol);if(!selesai)return;
    try{
      const body=idPermintaan?{idPermintaan}:{};
      const hasil=await panggil("/api/distribution/process",{method:"POST",body:JSON.stringify(body)});
      tampilkanToast(`Permintaan ${hasil.idPermintaan} diproses`);
      await layarAntreanDistribusi(hasil);
    }catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}
  }
  if(teratas)$("#prosesTeratas").onclick=event=>prosesTombol(event.currentTarget);
  $$("[data-proses-permintaan]").forEach(tombol=>tombol.onclick=event=>
    prosesTombol(event.currentTarget,event.currentTarget.dataset.prosesPermintaan));
  $$("[data-tolak-permintaan]").forEach(tombol=>tombol.onclick=async event=>{
    const pemicu=event.currentTarget;
    const selesai=kunciAksi(pemicu);if(!selesai)return;
    try{
      const alasan=await dialogMintaAlasan("Masukkan alasan penolakan permintaan darah.");
      if(alasan===null)return;
      await panggil(`/api/requests/${encodeURIComponent(pemicu.dataset.tolakPermintaan)}/reject`,{
        method:"POST",body:JSON.stringify({alasan})
      });
      tampilkanToast("Permintaan ditolak dan dikeluarkan dari antrean");
      await layarAntreanDistribusi();
    }catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}
  });
}
async function layarRiwayat(jenis="donation"){
  const bolehRiwayatDonasi=peran==="ADMIN"||peran==="PETUGAS_DONOR"||peran==="PENDONOR";
  const bolehRiwayatDistribusi=peran==="ADMIN"||peran==="PETUGAS_DONOR"||peran==="PETUGAS_RS";
  if(jenis==="donation"&&!bolehRiwayatDonasi)jenis="distribution";
  if(jenis==="distribution"&&!bolehRiwayatDistribusi)jenis="donation";
  const d=await panggil(`/api/history?type=${jenis}`);
  const catatan=d.riwayat.map(r=>jenis==="donation"
    ?`<li>${amanHtml(r.idSesi)} • ${amanHtml(r.tanggalSesi)} • ${amanHtml(r.pendonor)} (${amanHtml(r.idPendonor)})</li>`
    :`<li>${amanHtml(r.waktuDistribusi)} • ${amanHtml(r.idKantong)} • Permintaan ${amanHtml(r.idPermintaan)} • ${amanHtml(labelGolongan(r.golonganDarah))} ${amanHtml(labelEnum(r.jenisProduk))}</li>`).join("");
  const tombolDonasi=bolehRiwayatDonasi?`<button class="tombol ${jenis==="donation"?"":"sekunder"}" id="riwayatDonasi">Riwayat Donasi</button>`:"";
  const tombolDistribusi=bolehRiwayatDistribusi?`<button class="tombol ${jenis==="distribution"?"":"sekunder"}" id="riwayatDistribusi">Riwayat Distribusi</button>`:"";
  $("#konten").innerHTML=`<h1 class="judul-halaman">Riwayat/Laporan</h1><div class="aksi" style="margin-bottom:12px">${tombolDonasi}${tombolDistribusi}</div><article class="kartu"><ul class="peringatan-daftar">${catatan||"<li>Tidak ada riwayat yang dapat ditampilkan untuk akun ini.</li>"}</ul></article>`;
  if(bolehRiwayatDonasi)$("#riwayatDonasi").onclick=()=>layarRiwayat("donation");
  if(bolehRiwayatDistribusi)$("#riwayatDistribusi").onclick=()=>layarRiwayat("distribution");
}
function lapangan(nama,label,tipe="",placeholder="",pilihan="",batas={}){
  if(pilihan)return `<div class="lapangan"><label for="${nama}">${label}</label><select id="${nama}" name="${nama}">${pilihan}</select></div>`;
  if(tipe==="date"){
    const min=batas.min||(nama==="tanggalLahir"?"1900-01-01":""),maks=batas.maks||(nama==="tanggalLahir"?tanggalHariIni():"");
    return `<div class="lapangan"><label for="${nama}-tampilan">${label}</label><div class="pemilih-tanggal" data-min="${min}" data-maks="${maks}">
      <div class="masukan-tanggal"><input id="${nama}-tampilan" type="text" readonly required placeholder="Pilih tanggal" data-tanggal-tampilan><input id="${nama}" name="${nama}" type="hidden" data-tanggal-nilai><button class="tombol-kalender" type="button" aria-label="Buka kalender" aria-expanded="false"><svg viewBox="0 0 24 24" aria-hidden="true"><rect x="3" y="5" width="18" height="16" rx="2"/><path d="M16 3v4M8 3v4M3 10h18"/></svg></button></div>
      <div class="kalender" role="dialog" aria-label="Pilih tanggal" hidden><div class="kalender-kepala"><button type="button" data-bulan="-1" aria-label="Bulan sebelumnya">‹</button><select data-pilih-bulan aria-label="Pilih bulan"></select><select data-pilih-tahun aria-label="Pilih tahun"></select><button type="button" data-bulan="1" aria-label="Bulan berikutnya">›</button></div><div class="kalender-hari" aria-hidden="true"><span>Sen</span><span>Sel</span><span>Rab</span><span>Kam</span><span>Jum</span><span>Sab</span><span>Min</span></div><div class="kalender-grid" role="grid"></div></div>
    </div></div>`;
  }
  const batasAngka={
    beratKg:'min="0.1" max="300" step="any"',
    hemoglobin:'min="0" max="30" step="any"',
    sistolik:'min="0" max="300" step="1"',
    diastolik:'min="0" max="200" step="1"',
    jumlah:'min="1" step="1"'
  };
  const atributNumerik=tipe==="number"?(batasAngka[nama]||'step="1"'):"";
  return `<div class="lapangan"><label for="${nama}">${label}</label><input id="${nama}" name="${nama}" type="${tipe}" ${atributNumerik} placeholder="${placeholder}" required></div>`;
}
function golonganPilihan(terpilih=""){return ["O_POSITIF","O_NEGATIF","A_POSITIF","A_NEGATIF","B_POSITIF","B_NEGATIF","AB_POSITIF","AB_NEGATIF"].map(g=>`<option value="${g}" ${g===terpilih?"selected":""}>${labelGolongan(g)}</option>`).join("")}
function labelGolongan(golongan){return String(golongan??"").replace(/_POSITIF$/,"+").replace(/_NEGATIF$/,"-")}
function jumlahStokKompatibel(permintaan,produk){
  const kompatibelSelDarah={
    O_NEGATIF:["O_NEGATIF"],O_POSITIF:["O_NEGATIF","O_POSITIF"],
    A_NEGATIF:["O_NEGATIF","A_NEGATIF"],A_POSITIF:["O_NEGATIF","O_POSITIF","A_NEGATIF","A_POSITIF"],
    B_NEGATIF:["O_NEGATIF","B_NEGATIF"],B_POSITIF:["O_NEGATIF","O_POSITIF","B_NEGATIF","B_POSITIF"],
    AB_NEGATIF:["O_NEGATIF","A_NEGATIF","B_NEGATIF","AB_NEGATIF"],
    AB_POSITIF:["O_NEGATIF","O_POSITIF","A_NEGATIF","A_POSITIF","B_NEGATIF","B_POSITIF","AB_NEGATIF","AB_POSITIF"]
  };
  const kompatibelPlasma={
    O_NEGATIF:["O_NEGATIF","O_POSITIF","A_NEGATIF","A_POSITIF","B_NEGATIF","B_POSITIF","AB_NEGATIF","AB_POSITIF"],
    O_POSITIF:["O_NEGATIF","O_POSITIF","A_NEGATIF","A_POSITIF","B_NEGATIF","B_POSITIF","AB_NEGATIF","AB_POSITIF"],
    A_NEGATIF:["A_NEGATIF","A_POSITIF","AB_NEGATIF","AB_POSITIF"],
    A_POSITIF:["A_NEGATIF","A_POSITIF","AB_NEGATIF","AB_POSITIF"],
    B_NEGATIF:["B_NEGATIF","B_POSITIF","AB_NEGATIF","AB_POSITIF"],
    B_POSITIF:["B_NEGATIF","B_POSITIF","AB_NEGATIF","AB_POSITIF"],
    AB_NEGATIF:["AB_NEGATIF","AB_POSITIF"],
    AB_POSITIF:["AB_NEGATIF","AB_POSITIF"]
  };
  const pilihan=permintaan.jenisProduk==="PRC"?kompatibelSelDarah[permintaan.golonganDarah]:kompatibelPlasma[permintaan.golonganDarah];
  return produk.filter(p=>p.status==="TERSEDIA"&&p.jenisProduk===permintaan.jenisProduk&&pilihan?.includes(p.golonganDarah)).length;
}
function pilihanYaTidak(nama,label){return `<div class="lapangan"><label for="${nama}">${label}</label><select id="${nama}" name="${nama}"><option value="tidak">Tidak</option><option value="ya">Ya</option></select></div>`}
function tanggalHariIni(){
  const hari=new Date();
  return `${hari.getFullYear()}-${String(hari.getMonth()+1).padStart(2,"0")}-${String(hari.getDate()).padStart(2,"0")}`;
}
function amanHtml(nilai){
  const pengganti={"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"};
  return String(nilai??"").replace(/[&<>"']/g,karakter=>pengganti[karakter]);
}
function kunciAksi(elemen){
  const tombol=elemen instanceof HTMLFormElement
    ?elemen.querySelector('button[type="submit"],button:not([type])')
    :elemen;
  if(!tombol||tombol.disabled)return null;
  tombol.disabled=true;tombol.setAttribute("aria-busy","true");
  return()=>{tombol.disabled=false;tombol.removeAttribute("aria-busy")};
}
function kelasStatusStok(jumlah){
  const nilai=Number(jumlah);
  return nilai===0?"status-kritis":nilai<=4?"status-peringatan":"status-aman";
}
function siapkanKalender(konteks){
  for(const pembungkus of $$(".pemilih-tanggal",konteks)){
    const tampilan=$("[data-tanggal-tampilan]",pembungkus);
    const nilai=$("[data-tanggal-nilai]",pembungkus);
    const pemicu=$(".tombol-kalender",pembungkus);
    const kalender=$(".kalender",pembungkus);
    const kisi=$(".kalender-grid",pembungkus);
    const pilihanBulan=$("[data-pilih-bulan]",pembungkus);
    const pilihanTahun=$("[data-pilih-tahun]",pembungkus);
    const batasMin=pembungkus.dataset.min||"";
    const batasMaks=pembungkus.dataset.maks||"";
    const hariAwal=nilai.value||tanggalHariIni();
    const tanggalAwal=new Date(`${hariAwal}T12:00:00`);
    let tahun=tanggalAwal.getFullYear();
    let bulan=tanggalAwal.getMonth();
    const namaBulan=Array.from({length:12},(_,indeks)=>new Intl.DateTimeFormat("id-ID",{month:"long"}).format(new Date(2024,indeks,1)));

    function renderKalendar(){
      const tahunIni=new Date().getFullYear();
      const tahunMin=batasMin?Number(batasMin.slice(0,4)):tahunIni-100;
      const tahunMaks=batasMaks?Number(batasMaks.slice(0,4)):tahunIni+50;
      pilihanBulan.innerHTML=namaBulan.map((nama,indeks)=>{
        const kunciBulan=`${tahun}-${String(indeks+1).padStart(2,"0")}`;
        const nonaktif=(batasMin&&kunciBulan<batasMin.slice(0,7))||(batasMaks&&kunciBulan>batasMaks.slice(0,7));
        return `<option value="${indeks}" ${indeks===bulan?"selected":""} ${nonaktif?"disabled":""}>${nama}</option>`;
      }).join("");
      pilihanTahun.innerHTML=Array.from({length:tahunMaks-tahunMin+1},(_,indeks)=>tahunMin+indeks).map(angka=>`<option value="${angka}" ${angka===tahun?"selected":""}>${angka}</option>`).join("");
      const tanggalPertama=new Date(tahun,bulan,1);
      const jumlahHari=new Date(tahun,bulan+1,0).getDate();
      const jarakAwal=(tanggalPertama.getDay()+6)%7;
      const hariTerpilih=nilai.value;
      const tombolHari=Array.from({length:jarakAwal},()=>'<span class="hari-kosong" aria-hidden="true"></span>');
      for(let tanggal=1;tanggal<=jumlahHari;tanggal++){
        const iso=`${tahun}-${String(bulan+1).padStart(2,"0")}-${String(tanggal).padStart(2,"0")}`;
        const nonaktif=(batasMin&&iso<batasMin)||(batasMaks&&iso>batasMaks);
        const hariIni=iso===tanggalHariIni();
        tombolHari.push(`<button type="button" role="gridcell" data-tanggal="${iso}" class="${hariIni?"tanggal-hari-ini ":""}${iso===hariTerpilih?"tanggal-dipilih":""}" aria-label="${tanggal} ${namaBulan[bulan]} ${tahun}" aria-pressed="${iso===hariTerpilih}" ${nonaktif?"disabled":""}>${tanggal}</button>`);
      }
      kisi.innerHTML=tombolHari.join("");
      pembungkus.querySelector('[data-bulan="-1"]').disabled=!!batasMin&&`${tahun}-${String(bulan+1).padStart(2,"0")}`<=batasMin.slice(0,7);
      pembungkus.querySelector('[data-bulan="1"]').disabled=!!batasMaks&&`${tahun}-${String(bulan+1).padStart(2,"0")}`>=batasMaks.slice(0,7);
    }

    function tutupKalender(kembalikanFokus=false){
      kalender.hidden=true;
      pembungkus.classList.remove("kalender-terbuka");
      pemicu.setAttribute("aria-expanded","false");
      if(kembalikanFokus)tampilan.focus();
    }
    function bukaKalender(){
      $$(".kalender-terbuka").forEach(terbuka=>{
        terbuka.querySelector(".kalender").hidden=true;
        terbuka.querySelector(".tombol-kalender").setAttribute("aria-expanded","false");
        terbuka.classList.remove("kalender-terbuka");
      });
      renderKalendar();
      kalender.hidden=false;
      pembungkus.classList.add("kalender-terbuka");
      pemicu.setAttribute("aria-expanded","true");
    }
    pemicu.addEventListener("click",()=>kalender.hidden?bukaKalender():tutupKalender());
    tampilan.addEventListener("click",bukaKalender);
    tampilan.addEventListener("keydown",event=>{
      if(event.key==="Enter"||event.key===" "){event.preventDefault();bukaKalender()}
    });
    pembungkus.querySelectorAll("[data-bulan]").forEach(tombol=>tombol.addEventListener("click",()=>{
      const geser=Number(tombol.dataset.bulan);
      const baru=new Date(tahun,bulan+geser,1);
      tahun=baru.getFullYear();bulan=baru.getMonth();renderKalendar();
    }));
    pilihanBulan.addEventListener("change",()=>{bulan=Number(pilihanBulan.value);renderKalendar()});
    pilihanTahun.addEventListener("change",()=>{tahun=Number(pilihanTahun.value);renderKalendar()});
    kisi.addEventListener("click",event=>{
      const tombol=event.target.closest("[data-tanggal]");
      if(!tombol||tombol.disabled)return;
      nilai.value=tombol.dataset.tanggal;
      tampilan.value=new Intl.DateTimeFormat("id-ID",{day:"numeric",month:"long",year:"numeric"}).format(new Date(`${nilai.value}T12:00:00`));
      tutupKalender(true);
    });
    if(nilai.value){
      tampilan.value=new Intl.DateTimeFormat("id-ID",{day:"numeric",month:"long",year:"numeric"}).format(new Date(`${nilai.value}T12:00:00`));
    }
    renderKalendar();
  }
}
document.addEventListener("click",event=>{
  if(event.target instanceof Element&&!event.target.closest(".pemilih-tanggal")){
    $$(".kalender-terbuka").forEach(pembungkus=>{
      pembungkus.querySelector(".kalender").hidden=true;
      pembungkus.querySelector(".tombol-kalender").setAttribute("aria-expanded","false");
      pembungkus.classList.remove("kalender-terbuka");
    });
  }
});
document.addEventListener("keydown",event=>{
  if(event.key==="Escape")$$(".kalender-terbuka").forEach(pembungkus=>{
    pembungkus.querySelector(".kalender").hidden=true;
    pembungkus.querySelector(".tombol-kalender").setAttribute("aria-expanded","false");
    pembungkus.classList.remove("kalender-terbuka");
    pembungkus.querySelector("[data-tanggal-tampilan]").focus();
  });
});
function tampilkanToast(pesan,jenis="sukses"){
  const t=$("#toast");if(!t)return;
  clearTimeout(pengaturToast);
  t.textContent=pesan;t.className="toast tampil "+(jenis==="gagal"?"status-kritis":"status-aman");
  pengaturToast=setTimeout(()=>t.className="toast",3000);
}
function dialogKonfirmasi(pesan){
  return new Promise(selesai=>{
    const fokusSebelum=document.activeElement;
    const latar=document.createElement("div");latar.className="modal-backdrop";
    const modal=document.createElement("div");modal.className="modal";modal.setAttribute("role","dialog");modal.setAttribute("aria-modal","true");modal.setAttribute("aria-labelledby","judulKonfirmasi");
    const judul=document.createElement("h2");judul.id="judulKonfirmasi";judul.textContent="Konfirmasi";
    const isi=document.createElement("p");isi.textContent=pesan;
    const aksi=document.createElement("div");aksi.className="aksi";
    const ya=document.createElement("button");ya.id="ya";ya.className="tombol";ya.textContent="Ya";
    const tidak=document.createElement("button");tidak.id="tidak";tidak.className="tombol sekunder";tidak.textContent="Batal";
    aksi.append(ya,tidak);modal.append(judul,isi,aksi);latar.append(modal);document.body.append(latar);
    const tutup=hasil=>{latar.remove();if(fokusSebelum instanceof HTMLElement)fokusSebelum.focus();selesai(hasil)};
    ya.onclick=()=>tutup(true);tidak.onclick=()=>tutup(false);
    latar.addEventListener("keydown",event=>{
      if(event.key==="Escape"){event.preventDefault();tutup(false)}
      if(event.key==="Tab"){
        event.preventDefault();
        (document.activeElement===ya?tidak:ya).focus();
      }
    });
    ya.focus();
  });
}
function dialogMintaAlasan(pesan){
  return new Promise(selesai=>{
    const fokusSebelum=document.activeElement;
    const latar=document.createElement("div");latar.className="modal-backdrop";
    const modal=document.createElement("div");modal.className="modal";modal.setAttribute("role","dialog");modal.setAttribute("aria-modal","true");modal.setAttribute("aria-labelledby","judulAlasan");
    const judul=document.createElement("h2");judul.id="judulAlasan";judul.textContent="Alasan penolakan";
    const isi=document.createElement("p");isi.textContent=pesan;
    const bidang=document.createElement("div");bidang.className="lapangan";
    const label=document.createElement("label");label.textContent="Alasan";label.htmlFor="alasanPenolakan";
    const masukan=document.createElement("textarea");masukan.id="alasanPenolakan";masukan.required=true;
    const aksi=document.createElement("div");aksi.className="aksi";
    const simpan=document.createElement("button");simpan.className="tombol";simpan.textContent="Tolak permintaan";
    const batal=document.createElement("button");batal.className="tombol sekunder";batal.textContent="Batal";
    bidang.append(label,masukan);aksi.append(simpan,batal);modal.append(judul,isi,bidang,aksi);latar.append(modal);document.body.append(latar);
    const tutup=hasil=>{latar.remove();if(fokusSebelum instanceof HTMLElement)fokusSebelum.focus();selesai(hasil)};
    masukan.addEventListener("input",()=>masukan.setCustomValidity(""));
    simpan.onclick=()=>{
      const alasan=masukan.value.trim();
      if(!alasan){masukan.setCustomValidity("Alasan wajib diisi");masukan.reportValidity();return}
      tutup(alasan);
    };
    batal.onclick=()=>tutup(null);
    latar.addEventListener("keydown",event=>{
      if(event.key==="Escape"){event.preventDefault();tutup(null)}
      if(event.key==="Tab"){
        event.preventDefault();
        const fokus=[masukan,simpan,batal];
        const indeks=fokus.indexOf(document.activeElement);
        fokus[(indeks+(event.shiftKey?fokus.length-1:1))%fokus.length].focus();
      }
    });
    masukan.focus();
  });
}

token=sessionStorage.getItem(tokenKey);
if(!token)tampilanMasuk();else{
  panggil("/api/session").then(d=>{
    idPengguna=d.id;nama=d.nama;peran=d.peran;menu=d.menu;
    sessionStorage.setItem("donorin.id",idPengguna);sessionStorage.setItem("donorin.peran",peran);
    mulaiAplikasi();
  }).catch(galat=>{
    if(galat.status===401){tampilkanToast(galat.message,"gagal");return}
    sessionStorage.removeItem(tokenKey);sessionStorage.removeItem("donorin.id");sessionStorage.removeItem("donorin.peran");
    token=null;tampilanMasuk();
  });
}

function siapkanTema(){
  const tersimpan=localStorage.getItem("donorin.tema");
  const tema=tersimpan||"terang";
  document.documentElement.dataset.tema=tema;
}
function inisialNama(namaLengkap){
  return namaLengkap.trim().split(/\s+/).slice(0,2).map(kata=>kata[0]).join("").toUpperCase()||"DI";
}
function perbaruiSemuaTombolTema(){
  $$(".tombol-tema").forEach(perbaruiTombolTema);
}
function perbaruiTombolTema(tombol){
  if(!tombol)return;
  const malam=document.documentElement.dataset.tema==="malam";
  tombol.innerHTML=malam
    ?'<svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M4.93 4.93l1.42 1.42m11.3 11.3 1.42 1.42M2 12h2m16 0h2M4.93 19.07l1.42-1.42m11.3-11.3 1.42-1.42"/></svg>'
    :'<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M20.2 15.4A8.5 8.5 0 0 1 8.6 3.8 8.5 8.5 0 1 0 20.2 15.4Z"/></svg>';
  tombol.setAttribute("aria-label",malam?"Ganti ke tema siang":"Ganti ke tema malam");
  tombol.title=malam?"Ganti ke tema siang":"Ganti ke tema malam";
  tombol.onclick=()=>{
    const tema=document.documentElement.dataset.tema==="malam"?"terang":"malam";
    document.documentElement.dataset.tema=tema;localStorage.setItem("donorin.tema",tema);
    perbaruiSemuaTombolTema();
  };
}
