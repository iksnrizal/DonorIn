const $=(q,p=document)=>p.querySelector(q);const $$=(q,p=document)=>[...p.querySelectorAll(q)];
let token=sessionStorage.getItem("donorin.token")||null,peran=sessionStorage.getItem("donorin.peran")||"",nama="",idPengguna=sessionStorage.getItem("donorin.id")||"",menu=[],tabAktif="Dasbor";
const tokenKey="donorin.token";
let pengendaliTampilan=new AbortController(),pengaturToast;
siapkanTema();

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
    </form></section></main><div id="toast" class="toast" role="status"></div>`;
  perbaruiTombolTema($("#tombolTemaMasuk"));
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
  const pilihan=menu.map(x=>x==="Dashboard"?"Dasbor":x);
  for(const namaTab of pilihan){const b=document.createElement("button");b.className="tab-tombol";b.textContent=namaTab;b.onclick=()=>bukaTab(namaTab);$("#tabDaftar").append(b)}
  perbaruiTombolTema($("#tombolTema"));
  $("#tombolKeluar").onclick=()=>{sessionStorage.removeItem(tokenKey);sessionStorage.removeItem("donorin.peran");sessionStorage.removeItem("donorin.id");token=null;tampilanMasuk()};
  bukaTab(pilihan[0]||"Riwayat/Laporan");
}
async function bukaTab(namaTab){
  pengendaliTampilan.abort();pengendaliTampilan=new AbortController();
  tabAktif=namaTab;$$(".tab-tombol").forEach(b=>b.classList.toggle("aktif",b.textContent===namaTab));
  const konten=$("#konten");konten.innerHTML=`<h1 class="judul-halaman">${namaTab}</h1><div class="kartu-grid">${'<div class="kartu skeleton"></div>'.repeat(4)}</div>`;
  try{if(namaTab==="Dasbor")await layarDasbor();if(namaTab==="Data Pendonor")await layarPendonor();if(namaTab==="Skrining dan Donasi")layarSkrining();if(namaTab==="Stok Darah")await layarStok();if(namaTab==="Permintaan Rumah Sakit")await layarPermintaan();if(namaTab==="Distribusi")await layarDistribusi();if(namaTab==="Riwayat/Laporan")await layarRiwayat()}
  catch(e){if(e.name==="AbortError")return;tampilkanToast(e.message,"gagal");const pesan=document.createElement("div");pesan.className="kartu status-kritis";pesan.textContent=e.message;konten.append(pesan)}
}
async function layarDasbor(){
  const d=await panggil("/api/dashboard");let kartu="";
  for(const g of Object.keys(d.rekap)){const prc=d.rekap[g].PRC||0,ffp=d.rekap[g].FFP||0;kartu+=`<article class="kartu kartu-stok"><h3>${amanHtml(labelGolongan(g))}</h3><div class="stok-baris"><div><span>PRC</span><strong class="${kelasStatusStok(prc)}"> ${prc}</strong></div><div><span>FFP</span><strong class="${kelasStatusStok(ffp)}"> ${ffp}</strong></div></div></article>`}
  $("#konten").innerHTML=`<h1 class="judul-halaman">Dasbor</h1><div class="kartu-grid">${kartu}</div><div class="grid-dua" style="margin-top:16px"><article class="kartu"><h2>Rekap Peringatan</h2><ul class="peringatan-daftar">${(d.alerts||[]).map(x=>`<li class="${x.includes("hanya 0")?"status-kritis":"status-peringatan"}">${x}</li>`).join("")||"<li>Belum ada peringatan stok.</li>"}</ul></article><article class="kartu"><h2>Mendekati Kedaluwarsa</h2><ul class="peringatan-daftar">${(d.mendekatiKedaluwarsa||[]).map(p=>`<li>${amanHtml(p.idKantong)} • ${amanHtml(labelGolongan(p.golonganDarah))} • Sisa ${p.sisaHari} hari</li>`).join("")||"<li>Tidak ada kantong mendekati kedaluwarsa.</li>"}</ul></article></div>`;
}
async function layarPendonor(){
  const d=await panggil("/api/donors");
  const tabel=`<article class="kartu"><div class="tabel-wrap"><table class="tabel"><thead><tr><th>ID</th><th>Nama</th><th>Golongan</th><th>Telepon</th><th>Jadwal</th></tr></thead><tbody>${d.pendonor.map(p=>`<tr><td data-label="ID">${amanHtml(p.id)}</td><td data-label="Nama">${amanHtml(p.nama)}</td><td data-label="Golongan">${amanHtml(labelGolongan(p.golonganDarah))}</td><td data-label="Telepon">${amanHtml(p.telepon)}</td><td data-label="Jadwal">${amanHtml(p.tanggalJadwal||"-")}</td></tr>`).join("")}</tbody></table></div></article>`;
  if(peran==="PENDONOR"){
    const p=d.pendonor[0];
    const tanggalJadwal=p.tanggalJadwal?new Intl.DateTimeFormat("id-ID",{dateStyle:"full"}).format(new Date(`${p.tanggalJadwal}T12:00:00`)):"";
    const ringkasanJadwal=p.tanggalJadwal
      ?`<p><b>Tanggal donor:</b> ${tanggalJadwal}</p><p><b>Tempat donor:</b> DonorIn</p><p>Petugas DonorIn akan menghubungi Anda untuk memastikan jadwal dan memberikan detail lokasi.</p>`
      :"<p>Belum ada booking donor. Pilih tanggal yang diinginkan; petugas DonorIn akan mengonfirmasi jadwal dan detail lokasinya.</p>";
    const panduan=p.tanggalJadwal?`<article class="kartu panduan-donor"><h2>Tahapan Donor di DonorIn Setelah Booking</h2><p>Booking tersimpan masih berupa pengajuan. Tunggu konfirmasi petugas DonorIn mengenai jadwal dan lokasi sebelum berangkat.</p><ol class="langkah-donor"><li><span class="nomor-langkah">1</span><div><h3>Tunggu konfirmasi DonorIn</h3><p>Petugas akan memastikan jadwal serta memberi tahu lokasi dan waktu kedatangan.</p></div></li><li><span class="nomor-langkah">2</span><div><h3>Persiapkan diri</h3><p>Istirahat cukup, makan seperti biasa, minum air yang cukup, dan bawa identitas diri.</p></div></li><li><span class="nomor-langkah">3</span><div><h3>Datang ke lokasi DonorIn</h3><p>Datang sesuai waktu dan lokasi yang telah dikonfirmasi petugas, lalu lakukan registrasi.</p></div></li><li><span class="nomor-langkah">4</span><div><h3>Jalani pemeriksaan kesehatan</h3><p>Jawab pertanyaan petugas dengan jujur. Petugas akan menentukan kelayakan donor.</p></div></li><li><span class="nomor-langkah">5</span><div><h3>Donor jika dinyatakan layak</h3><p>Ikuti arahan petugas selama proses donor berlangsung.</p></div></li><li><span class="nomor-langkah">6</span><div><h3>Istirahat setelah donor</h3><p>Ikuti petunjuk perawatan. Segera beri tahu petugas jika merasa pusing atau tidak nyaman.</p></div></li></ol></article>`:"";
    $("#konten").innerHTML=`<h1 class="judul-halaman">Profil dan Jadwal Donor</h1><div class="grid-dua">${tabel}<article class="kartu"><h2>Jadwal dan Lokasi DonorIn</h2><div class="ringkasan-jadwal">${ringkasanJadwal}</div><h2>Booking Donor</h2><p>Pilih tanggal yang diinginkan. Jadwal dan lokasi akan dikonfirmasi oleh petugas DonorIn.</p><form id="formJadwal" class="grid-form">${lapangan("tanggalJadwal","Tanggal yang diinginkan","date","","",{min:tanggalHariIni()})}<button class="tombol">Ajukan booking donor</button></form></article></div>${panduan}`;
    siapkanKalender($("#formJadwal"));
    $("#formJadwal").onsubmit=async e=>{e.preventDefault();if(!$("#tanggalJadwal").value){tampilkanToast("Pilih tanggal booking terlebih dahulu","gagal");$("#tanggalJadwal-tampilan").focus();return}const selesai=kunciAksi(e.currentTarget);if(!selesai)return;try{await panggil(`/api/donors/${encodeURIComponent(p.id)}/schedule`,{method:"POST",body:JSON.stringify({tanggalJadwal:$("#tanggalJadwal").value})});tampilkanToast("Booking donor diajukan kepada DonorIn");layarPendonor()}catch(x){tampilkanToast(x.message,"gagal")}finally{selesai()}};
    return;
  }
  $("#konten").innerHTML=`<h1 class="judul-halaman">Data Pendonor</h1><div class="grid-dua">${tabel}<article class="kartu"><h2>Daftarkan Pendonor</h2><form id="formPendonor" class="grid-form">${lapangan("nama","Nama","text","Nama Lengkap")}${lapangan("telepon","Telepon","tel","0812")}${lapangan("tanggalLahir","Tanggal lahir","date","","",{maks:tanggalHariIni()})}${lapangan("golonganDarah","Golongan darah","select","",golonganPilihan())}${lapangan("beratKg","Berat (kg)","number","45")}${lapangan("alamat","Alamat","text","Alamat")}<button class="tombol" style="grid-column:1/-1">Simpan Pendonor</button></form></article></div>`;
  siapkanKalender($("#formPendonor"));
  $("#formPendonor").onsubmit=async e=>{e.preventDefault();if(!$("#tanggalLahir").value){tampilkanToast("Pilih tanggal lahir terlebih dahulu","gagal");$("#tanggalLahir-tampilan").focus();return}const selesai=kunciAksi(e.currentTarget);if(!selesai)return;const b=Object.fromEntries(new FormData(e.target).entries());try{await panggil("/api/donors",{method:"POST",body:JSON.stringify(b)});tampilkanToast("Pendonor berhasil ditambahkan");layarPendonor()}catch(x){tampilkanToast(x.message,"gagal")}finally{selesai()}};
}
function layarSkrining(){
  $("#konten").innerHTML=`<h1 class="judul-halaman">Skrining dan Donasi</h1><div class="grid-dua grid-penuh"><article class="kartu"><h2>Pemeriksaan</h2><form id="formSkrining" class="grid-form">${lapangan("pendonorId","ID Pendonor","text","DNR-0001")}${lapangan("beratKg","Berat (kg)","number","45")}${lapangan("hemoglobin","Hemoglobin","number","12.5")}${lapangan("sistolik","Sistolik","number","120")}${lapangan("diastolik","Diastolik","number","80")}${pilihanYaTidak("punyaPenyakitMenular","Penyakit menular")}${pilihanYaTidak("sedangSakit","Sedang sakit")}${pilihanYaTidak("hamilAtauMenyusui","Hamil atau menyusui")}<button class="tombol" style="grid-column:1/-1">Evaluasi kelayakan</button></form><div id="hasilSkrining" aria-live="polite"></div></article></div>`;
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
        try{const dicatat=await panggil("/api/donations",{method:"POST",body:JSON.stringify(b)});hasil.innerHTML=`<article class="kartu status-aman"><b>Donasi berhasil dicatat</b><p>${dicatat.pesan} • ${dicatat.idSesi}</p></article>`;tampilkanToast(dicatat.pesan)}
        catch(x){tampilkanToast(x.message,"gagal")}
        finally{selesaiDonasi()}
      };
    }catch(x){if(x.name==="AbortError")return;tampilkanToast(x.message,"gagal");const pesan=document.createElement("div");pesan.className="kartu status-kritis";pesan.style.marginTop="12px";pesan.textContent=x.message;$("#hasilSkrining").replaceChildren(pesan)}
    finally{selesai()}
  };
}
async function layarStok(){
  const d=await panggil("/api/stock");$("#konten").innerHTML=`<h1 class="judul-halaman">Stok Darah</h1><div class="aksi" style="margin-bottom:12px"><button id="ekspor" class="tombol">Ekspor CSV</button><button id="buang" class="tombol sekunder">Buang Kantong Kedaluwarsa</button></div><article class="kartu"><div class="filter-stok"><div class="lapangan"><label for="cariKantong">Cari ID kantong</label><input id="cariKantong" type="search" placeholder="BAG-0001"></div><div class="lapangan"><label for="filterGolongan">Golongan darah</label><select id="filterGolongan"><option value="">Semua golongan</option>${golonganPilihan()}</select></div><div class="lapangan"><label for="filterJenis">Jenis produk</label><select id="filterJenis"><option value="">Semua jenis</option><option>PRC</option><option>FFP</option></select></div><div class="lapangan"><label for="filterStatus">Status kantong</label><select id="filterStatus"><option value="">Semua status</option>${["TERSEDIA","DICADANGKAN","TERDISTRIBUSI","KEDALUWARSA","DIBUANG"].map(status=>`<option>${status}</option>`).join("")}</select></div></div><div class="tabel-wrap"><table class="tabel"><thead><tr><th>ID Kantong</th><th>Golongan</th><th>Jenis</th><th>Kedaluwarsa</th><th>Status</th></tr></thead><tbody>${d.produk.map(p=>`<tr data-kantong="${amanHtml(p.idKantong)}" data-golongan="${amanHtml(p.golonganDarah)}" data-jenis="${amanHtml(p.jenisProduk)}" data-status="${amanHtml(p.status)}"><td data-label="ID">${amanHtml(p.idKantong)}</td><td data-label="Golongan">${amanHtml(labelGolongan(p.golonganDarah))}</td><td data-label="Jenis">${amanHtml(p.jenisProduk)}</td><td data-label="Kedaluwarsa">${amanHtml(p.tanggalKedaluwarsa)}</td><td data-label="Status">${amanHtml(p.status)}</td></tr>`).join("")}</tbody></table><p id="stokKosong" hidden>Tidak ada kantong yang sesuai dengan filter.</p></div></article>`;
  const saringStok=()=>{
    const cari=$("#cariKantong").value.trim().toLowerCase();
    const golongan=$("#filterGolongan").value,jenis=$("#filterJenis").value,status=$("#filterStatus").value;
    let terlihat=0;
    $$(".tabel tbody tr").forEach(baris=>{
      const cocok=baris.dataset.kantong.toLowerCase().includes(cari)&&(!golongan||baris.dataset.golongan===golongan)&&(!jenis||baris.dataset.jenis===jenis)&&(!status||baris.dataset.status===status);
      baris.hidden=!cocok;if(cocok)terlihat++;
    });
    $("#stokKosong").hidden=terlihat>0;
  };
  ["#cariKantong","#filterGolongan","#filterJenis","#filterStatus"].forEach(pemilih=>$(pemilih).addEventListener("input",saringStok));
  $("#ekspor").onclick=async event=>{const selesai=kunciAksi(event.currentTarget);if(!selesai)return;try{const d=await panggil("/api/stock/export");const blob=new Blob([d.unduhan],{type:"text/csv;charset=utf-8"});const url=URL.createObjectURL(blob);const a=document.createElement("a");a.href=url;a.download="rekap-stok.csv";a.click();setTimeout(()=>URL.revokeObjectURL(url),1000)}catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}};
  $("#buang").onclick=async event=>{const selesai=kunciAksi(event.currentTarget);if(!selesai)return;try{const konfirmasi=await dialogKonfirmasi("Buang seluruh kantong kedaluwarsa?");if(!konfirmasi)return;const d=await panggil("/api/stock/discard-expired",{method:"POST",body:"{}"});tampilkanToast(d.pesan);layarStok()}catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}};
}
async function layarPermintaan(){
  const antrean=await panggil("/api/requests/queue");
  const htmlAntrean=antrean.antrean.map(r=>`<p><b>${amanHtml(r.prioritas)}</b> • ${amanHtml(r.idPermintaan)} • ${amanHtml(r.rumahSakit)}<br>${amanHtml(labelGolongan(r.golonganDarah))} ${amanHtml(r.jenisProduk)} • ${r.jumlah-r.jumlahTerpenuhi}/${r.jumlah} tersisa • ${amanHtml(r.status)}</p>`).join("")||"<p>Belum ada permintaan dalam antrean.</p>";
  if(peran==="ADMIN"){
    $("#konten").innerHTML=`<h1 class="judul-halaman">Antrean Permintaan Rumah Sakit</h1><article class="kartu"><p>Admin dapat memantau antrean. Pengajuan dan perubahan permintaan hanya dapat dilakukan Petugas RS.</p>${htmlAntrean}</article>`;
    return;
  }
  const d=await panggil("/api/requests");
  $("#konten").innerHTML=`<h1 class="judul-halaman">Permintaan Rumah Sakit</h1><div class="grid-dua"><article class="kartu"><h2>Ajukan Permintaan</h2><form id="formPermintaan" class="grid-form">${lapangan("golonganDarah","Golongan darah","select","",golonganPilihan())}${lapangan("jenisProduk","Jenis produk","select","",'<option>PRC</option><option>FFP</option>')}${lapangan("jumlah","Jumlah kantong","number","1")}${lapangan("prioritas","Prioritas","select","",'<option>BIASA</option><option>DARURAT</option><option>KRITIS</option>')}${lapangan("catatanKlinis","Catatan klinis","text","Kebutuhan pasien")}<button class="tombol" style="grid-column:1/-1">Ajukan Permintaan</button></form></article><article class="kartu"><h2>Permintaan Rumah Sakit Saya</h2>${d.permintaan.map(r=>`<p>${amanHtml(r.idPermintaan)} • ${amanHtml(labelGolongan(r.golonganDarah))} ${amanHtml(r.jenisProduk)}<br>${r.jumlahTerpenuhi}/${r.jumlah} terpenuhi • ${amanHtml(r.status)}</p>`).join("")||"<p>Belum ada permintaan.</p>"}</article><article class="kartu"><h2>Posisi Antrean Saya</h2>${htmlAntrean}</article></div>`;
  $("#formPermintaan").onsubmit=async e=>{e.preventDefault();const selesai=kunciAksi(e.currentTarget);if(!selesai)return;const b=Object.fromEntries(new FormData(e.target).entries());b.jumlah=Number(b.jumlah);try{await panggil("/api/requests",{method:"POST",body:JSON.stringify(b)});tampilkanToast("Permintaan masuk antrean");layarPermintaan()}catch(x){tampilkanToast(x.message,"gagal")}finally{selesai()}};
}
async function layarDistribusi(){
  const d=await panggil("/api/requests/queue");
  const atas=d.antrean?.[0];$("#konten").innerHTML=`<h1 class="judul-halaman">Distribusi</h1><article class="kartu"><h2>Permintaan Teratas</h2>${atas?`<p><b>${amanHtml(atas.idPermintaan)}</b> • ${amanHtml(atas.rumahSakit)}<br>${amanHtml(labelGolongan(atas.golonganDarah))} ${amanHtml(atas.jenisProduk)} • Jumlah ${atas.jumlah}</p>`:"<p>Tidak ada permintaan dalam antrean.</p>"}<button id="proses" class="tombol" ${atas?"":"disabled"}>Proses Permintaan</button><div id="ringkas"></div></article>`;
  $("#proses").onclick=async event=>{const selesai=kunciAksi(event.currentTarget);if(!selesai)return;try{const r=await panggil("/api/distribution/process",{method:"POST",body:"{}"});tampilkanToast(`Permintaan ${r.idPermintaan} diproses`);await layarDistribusi()}catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}};
}
async function layarRiwayat(jenis="donation"){
  const d=await panggil(`/api/history?type=${jenis}`);
  const catatan=d.riwayat.map(r=>jenis==="donation"
    ?`<li>${amanHtml(r.idSesi)} • ${amanHtml(r.tanggalSesi)} • ${amanHtml(r.pendonor)} (${amanHtml(r.idPendonor)})</li>`
    :`<li>${amanHtml(r.waktuDistribusi)} • ${amanHtml(r.idKantong)} • Permintaan ${amanHtml(r.idPermintaan)} • ${amanHtml(labelGolongan(r.golonganDarah))} ${amanHtml(r.jenisProduk)}</li>`).join("");
  $("#konten").innerHTML=`<h1 class="judul-halaman">Riwayat/Laporan</h1><div class="aksi" style="margin-bottom:12px"><button class="tombol ${jenis==="donation"?"":"sekunder"}" id="riwayatDonasi">Riwayat Donasi</button><button class="tombol ${jenis==="distribution"?"":"sekunder"}" id="riwayatDistribusi">Riwayat Distribusi</button></div><article class="kartu"><ul class="peringatan-daftar">${catatan||"<li>Tidak ada riwayat yang dapat ditampilkan untuk akun ini.</li>"}</ul></article>`;
  $("#riwayatDonasi").onclick=()=>layarRiwayat("donation");
  $("#riwayatDistribusi").onclick=()=>layarRiwayat("distribution");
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
function golonganPilihan(){return ["O_POSITIF","O_NEGATIF","A_POSITIF","A_NEGATIF","B_POSITIF","B_NEGATIF","AB_POSITIF","AB_NEGATIF"].map(g=>`<option value="${g}">${labelGolongan(g)}</option>`).join("")}
function labelGolongan(golongan){return String(golongan??"").replace(/_POSITIF$/,"+").replace(/_NEGATIF$/,"-")}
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
  return jumlah<5?"status-kritis":jumlah<10?"status-peringatan":"status-aman";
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

token=sessionStorage.getItem(tokenKey);
if(!token)tampilanMasuk();else{
  panggil("/api/session").then(d=>{
    idPengguna=d.id;nama=d.nama;peran=d.peran;menu=d.menu;
    sessionStorage.setItem("donorin.id",idPengguna);sessionStorage.setItem("donorin.peran",peran);
    mulaiAplikasi();
  }).catch(()=>{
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
