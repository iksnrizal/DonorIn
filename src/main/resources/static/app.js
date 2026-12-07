const $=(q,p=document)=>p.querySelector(q);const $$=(q,p=document)=>[...p.querySelectorAll(q)];
let token=sessionStorage.getItem("donorin.token")||null,peran=sessionStorage.getItem("donorin.peran")||"",nama="",idPengguna=sessionStorage.getItem("donorin.id")||"",menu=[],tabAktif="Dasbor";
const tokenKey="donorin.token";
const MAKS_HARI_BOOKING=60;
let pengendaliTampilan=new AbortController(),pengaturToast,pewaktuMaskotPemuatan;
const paginasiTabel=new WeakMap();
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
function siapkanPaginasiTabel(konten){
  const ukuranHalaman=25;
  for(const badan of $$("table tbody",konten)){
    if(badan.id==="barisStok"||badan.dataset.paginasiSiap)continue;
    const baris=[...badan.rows];
    if(baris.length<=ukuranHalaman||baris.some(item=>item.cells.length===1&&item.cells[0].hasAttribute("colspan")))continue;
    const pembungkus=badan.closest(".tabel-wrap");
    if(!pembungkus)continue;
    const navigasi=document.createElement("nav");
    navigasi.className="paginasi-tabel";
    navigasi.setAttribute("aria-label","Navigasi halaman tabel");
    const sebelumnya=document.createElement("button");
    sebelumnya.type="button";sebelumnya.className="tombol sekunder";sebelumnya.textContent="Sebelumnya";
    const label=document.createElement("span");
    label.setAttribute("aria-live","polite");
    const berikutnya=document.createElement("button");
    berikutnya.type="button";berikutnya.className="tombol sekunder";berikutnya.textContent="Berikutnya";
    navigasi.append(sebelumnya,label,berikutnya);
    pembungkus.after(navigasi);
    badan.dataset.paginasiSiap="true";
    const status={halaman:0,baris,render:null};
    status.render=()=>{
      const cocok=baris.filter(item=>item.dataset.filterMatch!=="false");
      const jumlahHalaman=Math.max(1,Math.ceil(cocok.length/ukuranHalaman));
      status.halaman=Math.min(status.halaman,jumlahHalaman-1);
      const tampil=new Set(cocok.slice(status.halaman*ukuranHalaman,(status.halaman+1)*ukuranHalaman));
      for(const item of baris)item.hidden=!tampil.has(item);
      navigasi.hidden=cocok.length<=ukuranHalaman;
      label.textContent=`Halaman ${status.halaman+1} dari ${jumlahHalaman} · ${cocok.length} baris`;
      sebelumnya.disabled=status.halaman===0;
      berikutnya.disabled=status.halaman+1>=jumlahHalaman;
    };
    sebelumnya.addEventListener("click",()=>{
      if(status.halaman>0){status.halaman--;status.render()}
    });
    berikutnya.addEventListener("click",()=>{
      const jumlahCocok=baris.filter(item=>item.dataset.filterMatch!=="false").length;
      if((status.halaman+1)*ukuranHalaman<jumlahCocok){status.halaman++;status.render()}
    });
    paginasiTabel.set(badan,status);
    status.render();
  }
}
function badgeStok(jumlah){
  return `<span class="badge ${kelasStatusStok(jumlah)}">${statusStok(jumlah)}</span>`;
}
function statusStok(jumlah){
  const nilai=Number(jumlah);
  return nilai===0?"Habis":nilai<5?"Kritis":"Cukup";
}
function tampilanPeringatanStok(rekap){
  const golongan=Object.entries(rekap||{});
  if(golongan.length&&golongan.every(([,produk])=>
    Number(produk.PRC||0)===0&&Number(produk.FFP||0)===0
  )){
    return '<li class="peringatan-item peringatan-stok-kosong"><span class="badge status-habis">Habis</span><span class="peringatan-teks">Stok masih kosong. Stok bertambah setelah donasi dicatat.</span></li>';
  }
  const peringatan=golongan.map(([kode,produk])=>{
    const stokRendah=[["PRC",Number(produk.PRC||0)],["FFP",Number(produk.FFP||0)]]
      .filter(([,jumlah])=>jumlah<5);
    if(!stokRendah.length)return "";
    const badge=stokRendah.some(([,jumlah])=>jumlah===0)
      ?'<span class="badge status-habis">Habis</span>'
      :'<span class="badge status-kritis">Kritis</span>';
    const detail=stokRendah.map(([jenis,jumlah])=>
      `${labelEnum(jenis)}: ${statusStok(jumlah)} (${jumlah} kantong)`
    ).join(" · ");
    return `<li class="peringatan-item">${badge}<span class="peringatan-teks">${amanHtml(labelGolongan(kode))} · ${amanHtml(detail)}</span></li>`;
  }).join("");
  return peringatan||'<li class="peringatan-kosong">Tidak ada stok yang perlu diwaspadai.</li>';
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
    const galat=new Error(d.pesan||"Permintaan gagal");
    galat.status=r.status;
    throw galat;
  }
  return d;
}
async function tampilanMasuk(){
  tabAktif="Masuk";
  let status;
  try{
    status=await panggil("/api/setup/status");
  }catch(error){
    document.body.innerHTML=`<main class="login-sampul"><section class="login-kartu kaca">
      <div class="merek"><img class="logo" src="/ikon.svg" alt=""><b>Donor<span>In</span></b></div>
      <h1 class="judul-halaman">DonorIn belum dapat dimuat</h1>
      <p class="pesan-galat" role="alert">${amanHtml(error.message)}</p>
      <button id="cobaMuatMasuk" class="tombol" type="button">Coba lagi</button>
    </section></main>`;
    $("#cobaMuatMasuk").onclick=()=>tampilanMasuk();
    return;
  }

  if(status.setupRequired&&!status.setupAllowed){
    document.body.innerHTML=`<main class="login-sampul"><section class="login-kartu kaca">
      <button id="tombolTemaMasuk" class="tombol-tema" type="button"></button>
      <div class="merek"><img class="logo" src="/ikon.svg" alt=""><b>Donor<span>In</span></b></div>
      <h1 class="judul-halaman">DonorIn belum disiapkan</h1>
      <p class="teks-bantu" role="status">Akun pengelola pertama hanya dapat dibuat di komputer yang menjalankan DonorIn. Minta pengelola komputer menyelesaikan setup, lalu muat ulang halaman ini.</p>
      <button id="cobaMuatMasuk" class="tombol" type="button">Muat ulang</button>
    </section></main>`;
    perbaruiTombolTema($("#tombolTemaMasuk"));
    $("#cobaMuatMasuk").onclick=()=>tampilanMasuk();
    return;
  }

  if(status.setupRequired){
    document.body.innerHTML=`<main class="login-sampul"><div id="maskotSetup" hidden></div><section class="login-kartu kaca" aria-labelledby="judulAdminAwal">
      <button id="tombolTemaMasuk" class="tombol-tema" type="button"></button>
      <div class="merek"><img class="logo" src="/ikon.svg" alt=""><b>Donor<span>In</span></b></div>
      <p class="tagline">Setetes Darah, Sejuta Harapan.</p>
      <h1 id="judulAdminAwal" class="judul-halaman">Setup Awal: Buat Akun Pengelola</h1>
      <p class="teks-bantu">Buat akun pengelola pertama di komputer ini. Tidak ada akun bawaan; data akun disimpan lokal.</p>
      <form id="formAdminAwal" class="grid-form">
        <div class="lapangan"><label for="setupNama">Nama</label><input id="setupNama" name="nama" required autocomplete="name"></div>
        <div class="lapangan"><label for="setupUsername">Username</label><input id="setupUsername" name="username" required minlength="3" maxlength="30" pattern="[A-Za-z0-9._-]{3,30}" autocomplete="username" placeholder="3-30 huruf, angka, titik, _ atau -"></div>
        <div class="lapangan"><label for="setupTelepon">Nomor HP</label><input id="setupTelepon" name="telepon" type="tel" inputmode="tel" pattern="(?:\\+62|62|0)8[1-9][0-9]{7,10}" maxlength="16" required placeholder="08… atau +62…" autocomplete="tel" title="Gunakan format nomor HP Indonesia, misalnya 08 atau +62"></div>
        ${lapangan("tanggalLahir","Tanggal lahir","date","","",{min:"1900-01-01",maks:tanggalMaksAdmin()})}
        <div class="lapangan"><label for="setupPassword">Kata sandi (minimal 8 karakter)</label><input id="setupPassword" name="password" type="password" minlength="8" required autocomplete="new-password"></div>
        <div class="lapangan"><label for="setupKonfirmasiPassword">Konfirmasi kata sandi</label><input id="setupKonfirmasiPassword" name="konfirmasiPassword" type="password" minlength="8" required autocomplete="new-password"></div>
        <button class="tombol" type="submit" style="grid-column:1/-1">Buat akun pengelola</button>
      </form>
    </section></main><div id="toast" class="toast" role="status" aria-live="polite"></div>`;
    tampilMaskot($("#maskotSetup"),"maskot-sapa",{ukuran:"lg",login:true});
    perbaruiTombolTema($("#tombolTemaMasuk"));
    siapkanDropdownTanggalLahir($("#formAdminAwal"));
    siapkanLihatSandi($("#formAdminAwal"));
    const kataSandiAwal=$("#setupPassword");
    const konfirmasiKataSandi=$("#setupKonfirmasiPassword");
    const validasiKonfirmasi=()=>{
      konfirmasiKataSandi.setCustomValidity(konfirmasiKataSandi.value&&
        konfirmasiKataSandi.value!==kataSandiAwal.value
        ?"Konfirmasi kata sandi tidak cocok":"");
    };
    kataSandiAwal.addEventListener("input",validasiKonfirmasi);
    konfirmasiKataSandi.addEventListener("input",validasiKonfirmasi);
    $("#formAdminAwal").onsubmit=async event=>{
      event.preventDefault();
      const selesai=kunciAksi(event.currentTarget);if(!selesai)return;
      try{
        const tanggalLahir=$("#tanggalLahir").value;
        if(!/^\d{4}-\d{2}-\d{2}$/.test(tanggalLahir)){
          tampilkanToast("Pilih tanggal lahir lengkap dari kalender","gagal");
          $("#tanggalLahir-tampilan").focus();
          return;
        }
        const data=Object.fromEntries(new FormData(event.currentTarget).entries());
        const admin=await panggil("/api/setup",{method:"POST",body:JSON.stringify(data)});
        await tampilanMasuk();
        $("#username").value=admin.username;
        $("#password").focus();
        tampilkanToast(`Akun pengelola ${admin.username} berhasil dibuat. Silakan masuk.`);
      }catch(error){
        if(error.status===403){
          await tampilanMasuk();
          tampilkanToast("Akun pengelola awal sudah dibuat. Silakan masuk.");
        }else tampilkanToast(error.message,"gagal");
      }
      finally{selesai()}
    };
    return;
  }

  document.body.innerHTML=`<main class="login-sampul"><div id="maskotLogin" hidden></div><section class="login-kartu kaca" aria-labelledby="judulMasuk">
    <button id="tombolTemaMasuk" class="tombol-tema" type="button"></button>
    <div class="merek"><img class="logo" src="/ikon.svg" alt=""><b>Donor<span>In</span></b></div><p class="tagline">Setetes Darah, Sejuta Harapan.</p>
    <h1 id="judulMasuk" class="judul-halaman">Masuk ke DonorIn</h1><form id="formMasuk" class="grid-form">
      <div class="lapangan"><label for="username">Username</label><input id="username" name="username" required autocomplete="username" placeholder="Masukkan username"></div>
      <div class="lapangan"><label for="password">Kata sandi</label><input id="password" name="password" required type="password" autocomplete="current-password"></div>
      <button class="tombol" type="submit" style="grid-column:1/-1">Masuk</button>
    </form><p class="tautan-daftar">Belum punya akun? <button id="tautanDaftarPendonor" class="tautan" type="button">Daftar sebagai pendonor</button></p></section></main><div id="toast" class="toast" role="status" aria-live="polite"></div>`;
  tampilMaskot($("#maskotLogin"),"maskot-sapa",{ukuran:"lg",login:true});
  perbaruiTombolTema($("#tombolTemaMasuk"));
  siapkanLihatSandi($("#formMasuk"));
  $("#tautanDaftarPendonor").onclick=()=>tampilanDaftarPendonor();
  $("#formMasuk").onsubmit=async event=>{
    event.preventDefault();
    const selesai=kunciAksi(event.currentTarget);if(!selesai)return;
    try{
      const data=await panggil("/api/login",{method:"POST",body:JSON.stringify({username:$("#username").value,password:$("#password").value})});
      token=data.token;idPengguna=data.id;sessionStorage.setItem(tokenKey,token);sessionStorage.setItem("donorin.id",idPengguna);sessionStorage.setItem("donorin.peran",data.peran);
      nama=data.nama;peran=data.peran;menu=data.menu;
      if(data.wajibGantiKataSandi)tampilanGantiKataSandi(true);
      else{mulaiAplikasi();tampilkanToast("Berhasil masuk")}
    }catch(error){tampilkanToast(error.message,"gagal")}
    finally{selesai()}
  };
}
function tampilanDaftarPendonor(){
  document.body.innerHTML=`<main class="login-sampul"><section class="login-kartu kaca" aria-labelledby="judulDaftar">
    <button id="tombolTemaDaftar" class="tombol-tema" type="button"></button>
    <div class="merek"><img class="logo" src="/ikon.svg" alt=""><b>Donor<span>In</span></b></div>
    <h1 id="judulDaftar" class="judul-halaman">Daftar sebagai pendonor</h1>
    <p class="teks-bantu">Lengkapi profil dasar. Golongan darah dan data kesehatan belum diminta pada tahap pendaftaran.</p>
    <form id="formDaftarPendonor" class="grid-form">
      <div class="lapangan"><label for="namaPendaftar">Nama lengkap</label><input id="namaPendaftar" name="nama" required minlength="2" autocomplete="name"></div>
      <div class="lapangan"><label for="usernamePendaftar">Username</label><input id="usernamePendaftar" name="username" type="text" required minlength="3" maxlength="30" pattern="[A-Za-z0-9._-]{3,30}" autocomplete="username" placeholder="3-30 huruf, angka, titik, _ atau -"></div>
      ${lapangan("tanggalLahir","Tanggal lahir","date","","",{min:tanggalMinUsiaPendonor(),maks:tanggalMaksAdmin()})}
      ${lapangan("jenisKelamin","Jenis kelamin","select","",'<option value="" disabled selected>Pilih jenis kelamin</option><option value="LAKI_LAKI">Laki-laki</option><option value="PEREMPUAN">Perempuan</option>')}
      <div class="lapangan"><label for="teleponPendaftar">Nomor HP</label><input id="teleponPendaftar" name="telepon" type="tel" inputmode="tel" required placeholder="08xx atau +62 8xx" autocomplete="tel"></div>
      <div class="lapangan form-penuh"><label for="alamatPendaftar">Alamat</label><textarea id="alamatPendaftar" name="alamat" required minlength="3" autocomplete="street-address"></textarea></div>
      <div class="lapangan"><label for="passwordPendaftar">Kata sandi</label><input id="passwordPendaftar" name="password" type="password" minlength="8" required autocomplete="new-password"></div>
      <div class="aksi form-penuh"><button class="tombol" type="submit">Buat akun</button><button id="kembaliKeMasuk" class="tombol sekunder" type="button">Kembali ke masuk</button></div>
    </form>
  </section></main><div id="toast" class="toast" role="status" aria-live="polite"></div>`;
  perbaruiTombolTema($("#tombolTemaDaftar"));
  siapkanDropdownTanggalLahir($("#formDaftarPendonor"));
  siapkanLihatSandi($("#formDaftarPendonor"));
  $("#kembaliKeMasuk").onclick=()=>tampilanMasuk();
  $("#formDaftarPendonor").onsubmit=async event=>{
    event.preventDefault();
    const form=event.currentTarget,selesai=kunciAksi(form);if(!selesai)return;
    try{
      const tanggalLahir=$("#tanggalLahir").value;
      if(!/^\d{4}-\d{2}-\d{2}$/.test(tanggalLahir)){
        tampilkanToast("Pilih tanggal lahir lengkap dari kalender","gagal");
        $("#tanggalLahir-tampilan").focus();
        return;
      }
      const data=Object.fromEntries(new FormData(form).entries());
      await panggil("/api/donors/register",{method:"POST",body:JSON.stringify(data)});
      await tampilanMasuk();
      $("#username").value=data.username;
      $("#password").focus();
      tampilkanToast(`Akun pendonor ${data.username} berhasil dibuat. Silakan masuk dengan username tersebut.`);
    }catch(error){tampilkanToast(error.message,"gagal")}
    finally{selesai()}
  };
}
function mulaiAplikasi(){
  document.body.innerHTML=`<div class="blob satu"></div><div class="blob dua"></div><div class="blob tiga"></div><div class="lapisan">
    <nav class="tab-atas" aria-label="Navigasi utama">
      <div class="nav-kepala">
        <div class="merek"><img class="logo" src="/ikon.svg" alt=""><b>Donor<span>In</span></b></div>
        <div class="nav-aksi">
          <div class="profil-menu-pembungkus">
            <button id="tombolProfil" class="profil-pengguna" type="button" aria-label="Menu profil" aria-expanded="false" aria-haspopup="true">
              <span id="avatarPengguna" class="avatar-pengguna" aria-hidden="true">DI</span>
              <span class="profil-info"><b id="namaProfil"></b><small id="peranProfil"></small></span>
            </button>
            <div id="menuProfil" class="menu-profil" hidden><button id="tombolGantiKataSandi" type="button">Ganti kata sandi</button></div>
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
  const tabDaftar=$("#tabDaftar");
  for(const namaTab of pilihan){
    const b=document.createElement("button");
    b.className="tab-tombol";b.dataset.tab=namaTab;b.setAttribute("aria-label",namaTab);
    b.innerHTML=`${ikonNavigasi(namaTab)}<span></span>`;
    b.querySelector("span").textContent=namaTab;
    tabDaftar.append(b);
  }
  tabDaftar.addEventListener("click",event=>{
    if(!(event.target instanceof Element))return;
    const tombol=event.target.closest("[data-tab]");
    if(tombol&&tabDaftar.contains(tombol))bukaTab(tombol.dataset.tab);
  });
  perbaruiTombolTema($("#tombolTema"));
  $("#tombolProfil").onclick=()=>{
    const menuProfil=$("#menuProfil"),dibuka=menuProfil.hidden;
    menuProfil.hidden=!dibuka;$("#tombolProfil").setAttribute("aria-expanded",String(dibuka));
  };
  $("#tombolGantiKataSandi").onclick=()=>{
    $("#menuProfil").hidden=true;$("#tombolProfil").setAttribute("aria-expanded","false");
    tampilanGantiKataSandi(false);
  };
  document.addEventListener("click",event=>{
    if(!event.target.closest(".profil-menu-pembungkus")){
      const menuProfil=$("#menuProfil");
      if(menuProfil){menuProfil.hidden=true;$("#tombolProfil").setAttribute("aria-expanded","false")}
    }
  });
  $("#tombolKeluar").onclick=()=>{sessionStorage.removeItem(tokenKey);sessionStorage.removeItem("donorin.peran");sessionStorage.removeItem("donorin.id");token=null;tampilanMasuk()};
  bukaTab(pilihan[0]||"Riwayat/Laporan");
}
function tampilanGantiKataSandi(wajib=false){
  const latar=document.createElement("div");
  latar.className= wajib ? "login-sampul" : "modal-backdrop";
  if(wajib){
    document.body.innerHTML=`<div class="blob satu"></div><div class="blob dua"></div><main id="kontenSandi" class="login-sampul"></main><div id="toast" class="toast" role="status" aria-live="polite"></div>`;
  }
  const modal=document.createElement("section");
  modal.className=wajib?"login-kartu kaca":"modal";
  modal.setAttribute("role","dialog");modal.setAttribute("aria-modal","true");
  modal.setAttribute("aria-labelledby","judulGantiKataSandi");
  modal.innerHTML=`${wajib?'<button id="tombolTemaSandi" class="tombol-tema" type="button"></button><div class="merek"><img class="logo" src="/ikon.svg" alt=""><b>Donor<span>In</span></b></div>':""}
    <h2 id="judulGantiKataSandi">${wajib?"Ganti kata sandi sebelum melanjutkan":"Ganti kata sandi"}</h2>
    ${wajib?'<p class="teks-bantu">Kata sandi sementara harus diganti sebelum akun dapat digunakan.</p>':""}
    <form id="formGantiKataSandi" class="grid-form">
      <div class="lapangan"><label for="kataSandiLama">Kata sandi lama</label><input id="kataSandiLama" name="kataSandiLama" type="password" required autocomplete="current-password"></div>
      <div class="lapangan"><label for="kataSandiBaru">Kata sandi baru (minimal 8 karakter)</label><input id="kataSandiBaru" name="kataSandiBaru" type="password" minlength="8" required autocomplete="new-password"></div>
      <div class="lapangan"><label for="konfirmasiKataSandi">Konfirmasi kata sandi baru</label><input id="konfirmasiKataSandi" name="konfirmasiKataSandi" type="password" minlength="8" required autocomplete="new-password"></div>
      <div class="aksi form-penuh"><button class="tombol" type="submit">Simpan kata sandi</button>
        ${wajib?'<button id="keluarSaatWajibGanti" class="tombol sekunder" type="button">Keluar</button>':'<button id="batalGantiKataSandi" class="tombol sekunder" type="button">Batal</button>'}
      </div>
    </form>`;
  if(wajib){$("#kontenSandi").append(modal);perbaruiTombolTema($("#tombolTemaSandi"))}
  else{latar.append(modal);document.body.append(latar)}
  siapkanLihatSandi(modal);
  const form=$("#formGantiKataSandi"),baru=$("#kataSandiBaru"),konfirmasi=$("#konfirmasiKataSandi");
  const validasi=()=>konfirmasi.setCustomValidity(konfirmasi.value&&konfirmasi.value!==baru.value?"Konfirmasi kata sandi tidak cocok":"");
  baru.addEventListener("input",validasi);konfirmasi.addEventListener("input",validasi);
  if(wajib)$("#keluarSaatWajibGanti").onclick=()=>{sessionStorage.removeItem(tokenKey);sessionStorage.removeItem("donorin.peran");sessionStorage.removeItem("donorin.id");token=null;tampilanMasuk()};
  else $("#batalGantiKataSandi").onclick=()=>latar.remove();
  form.onsubmit=async event=>{
    event.preventDefault();const selesai=kunciAksi(form);if(!selesai)return;
    try{
      const data=Object.fromEntries(new FormData(form).entries());
      await panggil("/api/account/password",{method:"POST",body:JSON.stringify(data)});
      if(wajib){mulaiAplikasi();tampilkanToast("Kata sandi diperbarui. Berhasil masuk.")}
      else{latar.remove();tampilkanToast("Kata sandi berhasil diperbarui")}
    }catch(error){tampilkanToast(error.message,"gagal")}
    finally{selesai()}
  };
  $("#kataSandiLama").focus();
}
async function bukaTab(namaTab,idPendonor=""){
  clearTimeout(pewaktuMaskotPemuatan);
  pewaktuMaskotPemuatan=null;
  pengendaliTampilan.abort();pengendaliTampilan=new AbortController();
  tabAktif=namaTab;$$(".tab-tombol").forEach(b=>b.classList.toggle("aktif",b.dataset.tab===namaTab));
  const tabKonten=namaTab==="Profil & Jadwal Saya"?"Data Pendonor":namaTab;
  const konten=$("#konten");konten.classList.remove("halaman-masuk");
  konten.innerHTML=`<h1 class="judul-halaman">${namaTab}</h1><div class="kartu skeleton" aria-label="Memuat halaman"><div id="maskotPemuatan" class="maskot-loading"></div></div>`;
  const wadahPemuatan=$("#maskotPemuatan");
  const pewaktuLokal=setTimeout(()=>{
    if(document.contains(wadahPemuatan))
      tampilMaskot(wadahPemuatan,"maskot-samping",{ukuran:"sm",interaktif:false,loading:true});
  },400);
  pewaktuMaskotPemuatan=pewaktuLokal;
  try{if(tabKonten==="Dasbor")await layarDasbor();if(tabKonten==="Data Pendonor")await layarPendonor();if(tabKonten==="Jadwal Donor")await layarJadwalDonor();if(tabKonten==="Skrining dan Donasi")await layarSkrining(idPendonor);if(tabKonten==="Stok Darah")await layarStok();if(tabKonten==="Rumah Sakit")await layarRumahSakit();if(tabKonten==="Akun Staf")await layarStaf();if(tabKonten==="Antrean & Distribusi")await layarAntreanDistribusi();if(tabKonten==="Permintaan Rumah Sakit")await layarPermintaan();if(tabKonten==="Riwayat/Laporan")await layarRiwayat()}
  catch(e){if(e.name==="AbortError")return;tampilkanToast(e.message,"gagal");const pesan=document.createElement("div");pesan.className="kartu status-kritis";pesan.textContent=e.message;konten.replaceChildren(pesan)}
  finally{
    clearTimeout(pewaktuLokal);
    if(pewaktuMaskotPemuatan===pewaktuLokal)pewaktuMaskotPemuatan=null;
    if(document.contains(konten))konten.classList.add("halaman-masuk");
  }
}
async function layarDasbor(){
  const d=await panggil("/api/dashboard");let kartu="";
  for(const g of Object.keys(d.rekap)){
    const prc=d.rekap[g].PRC||0,ffp=d.rekap[g].FFP||0;
    kartu+=`<article class="kartu kartu-stok"><h3>${amanHtml(labelGolongan(g))}</h3><div class="stok-baris"><section class="stok-produk"><span class="stok-label" title="Sel Darah Merah (Packed Red Cells)">PRC</span><span class="stok-jumlah"><strong data-count="${amanHtml(prc)}">0</strong><span>kantong</span></span>${badgeStok(prc)}</section><section class="stok-produk"><span class="stok-label">Plasma (FFP)</span><span class="stok-jumlah"><strong data-count="${amanHtml(ffp)}">0</strong><span>kantong</span></span>${badgeStok(ffp)}</section></div></article>`;
  }
  const peringatan=tampilanPeringatanStok(d.rekap);
  const kedaluwarsa=(d.mendekatiKedaluwarsa||[]).map(p=>{
    const sisaHari=Number(p.sisaHari);
    const kelasHari=sisaHari<=7?" status-peringatan":"";
    return `<li class="kedaluwarsa-item"><span class="kedaluwarsa-detail">${amanHtml(p.idKantong)} · ${amanHtml(labelGolongan(p.golonganDarah))}</span><span class="kedaluwarsa-hari${kelasHari}">Sisa ${amanHtml(p.sisaHari)} hari</span></li>`;
  }).join("")||'<li class="peringatan-kosong">Tidak ada kantong mendekati kedaluwarsa.</li>';
  const semuaStokKosong=Object.keys(d.rekap||{}).length>0&&Object.values(d.rekap).every(stok=>(stok.PRC||0)===0&&(stok.FFP||0)===0);
  const langkahSelanjutnya={
    ADMIN:"Pantau stok, kelola rumah sakit, dan akun staf.",
    PETUGAS_DONOR:"Tinjau jadwal, lakukan skrining, dan catat donasi.",
    PETUGAS_RS:"Pantau permintaan dan posisi antrean rumah sakit Anda.",
    PENDONOR:"Periksa jadwal donor dan ikuti konfirmasi petugas."
  }[peran]||"Tinjau informasi terbaru di DonorIn.";
  $("#konten").innerHTML=`<div class="dasbor-sapaan"><div><h1>Halo, ${amanHtml(nama)}</h1><p>Langkah berikutnya: ${langkahSelanjutnya}</p></div><div id="maskotDasbor" class="maskot-dasbor" hidden></div></div><div class="kartu-grid">${kartu}</div><div class="grid-dua" style="margin-top:16px"><article class="kartu"><h2>Rekap Peringatan</h2><ul class="peringatan-daftar">${peringatan}</ul>${semuaStokKosong?'<div class="empty-state maskot-empty-wrapper"><div id="maskotStokKosong" class="maskot-empty-state" hidden></div><p>Belum ada stok darah yang tercatat.</p></div>':""}</article><article class="kartu"><h2>Mendekati Kedaluwarsa</h2><ul class="peringatan-daftar">${kedaluwarsa}</ul></article></div>`;
  tampilMaskot($("#maskotDasbor"),"maskot-sapa",{ukuran:"md"});
  if(semuaStokKosong)tampilkanMaskotKosong($("#maskotStokKosong"));
  animasiAngkaStok();
}
async function layarPendonor(pendonorBaru=null){
  const d=await panggil("/api/donors");
  const tabel=`<article class="kartu"><div class="tabel-wrap"><table class="tabel"><thead><tr><th>ID</th><th>Nama</th><th>Username</th><th>Golongan</th><th>Telepon</th><th>Jadwal</th></tr></thead><tbody>${d.pendonor.map(p=>`<tr><td data-label="ID">${amanHtml(p.id)}</td><td data-label="Nama">${amanHtml(p.nama)}</td><td data-label="Username">${amanHtml(p.username||"-")}</td><td data-label="Golongan">${amanHtml(p.golonganDarah?labelGolongan(p.golonganDarah):"Belum diisi")}</td><td data-label="Telepon">${amanHtml(p.telepon)}</td><td data-label="Jadwal">${amanHtml(p.tanggalJadwal||"-")}</td></tr>`).join("")}</tbody></table></div></article>`;
  if(peran==="PENDONOR"){
    const p=d.pendonor[0];
    const tanggalJadwal=p.tanggalJadwal?new Intl.DateTimeFormat("id-ID",{dateStyle:"full"}).format(new Date(`${p.tanggalJadwal}T12:00:00`)):"";
    const jadwalAktif=Boolean(p.tanggalJadwal&&p.tanggalJadwal>=tanggalHariIni()&&["DIAJUKAN","DIKONFIRMASI"].includes(p.statusJadwal));
    const ringkasanJadwal=p.tanggalJadwal
      ?`<p><b>Tanggal donor:</b> ${amanHtml(tanggalJadwal)}</p><p><b>Status:</b> ${badgeStatus(p.statusJadwal)}</p>${p.catatanJadwal?`<p><b>Catatan petugas:</b> ${amanHtml(p.catatanJadwal)}</p>`:""}<p><b>Tempat donor:</b> DonorIn</p>`
      :'<div class="empty-state maskot-empty-wrapper"><div id="maskotBookingKosong" class="maskot-empty-state" hidden></div><p>Belum ada booking donor. Pilih tanggal yang diinginkan; petugas DonorIn akan mengonfirmasi jadwal dan detail lokasinya.</p></div>';
    const formJadwal=jadwalAktif?"":`<h2>Booking Donor</h2><p>Pilih tanggal dalam ${MAKS_HARI_BOOKING} hari ke depan. Jadwal dan lokasi akan dikonfirmasi oleh petugas DonorIn.</p><form id="formJadwal" class="grid-form">${lapangan("tanggalJadwal","Tanggal yang diinginkan","date","","",{min:tanggalHariIni(),maks:tanggalMaksBooking()})}<button class="tombol">Ajukan booking donor</button></form>`;
    const tombolBatal=jadwalAktif?'<button id="batalkanJadwal" class="tombol sekunder">Batalkan jadwal</button>':"";
    const panduan=p.tanggalJadwal?`<article class="kartu panduan-donor"><h2>Tahapan Donor di DonorIn Setelah Booking</h2><p>Tunggu konfirmasi petugas DonorIn mengenai jadwal dan lokasi sebelum berangkat.</p><ol class="langkah-donor"><li><span class="nomor-langkah">1</span><div><h3>Tunggu konfirmasi DonorIn</h3><p>Petugas akan memastikan jadwal serta memberi tahu lokasi dan waktu kedatangan.</p></div></li><li><span class="nomor-langkah">2</span><div><h3>Persiapkan diri</h3><p>Istirahat cukup, makan seperti biasa, minum air yang cukup, dan bawa identitas diri.</p></div></li><li><span class="nomor-langkah">3</span><div><h3>Datang ke lokasi DonorIn</h3><p>Datang sesuai waktu dan lokasi yang telah dikonfirmasi petugas, lalu lakukan registrasi.</p></div></li><li><span class="nomor-langkah">4</span><div><h3>Jalani pemeriksaan kesehatan</h3><p>Jawab pertanyaan petugas dengan jujur. Petugas akan menentukan kelayakan donor.</p></div></li><li><span class="nomor-langkah">5</span><div><h3>Donor jika dinyatakan layak</h3><p>Ikuti arahan petugas selama proses donor berlangsung.</p></div></li><li><span class="nomor-langkah">6</span><div><h3>Istirahat setelah donor</h3><p>Ikuti petunjuk perawatan. Segera beri tahu petugas jika merasa pusing atau tidak nyaman.</p></div></li></ol></article>`:"";
    $("#konten").innerHTML=`<h1 class="judul-halaman">Profil dan Jadwal Donor</h1><div class="grid-dua">${tabel}<article class="kartu"><h2>Jadwal dan Lokasi DonorIn</h2><div class="ringkasan-jadwal">${ringkasanJadwal}</div>${tombolBatal}${formJadwal}</article></div>${panduan}`;
    siapkanPaginasiTabel($("#konten"));
    if(!p.tanggalJadwal)tampilkanMaskotKosong($("#maskotBookingKosong"));
    if(jadwalAktif)$("#batalkanJadwal").onclick=async event=>{const selesai=kunciAksi(event.currentTarget);if(!selesai)return;try{if(!await dialogKonfirmasi("Batalkan jadwal donor ini?"))return;await panggil(`/api/donors/${encodeURIComponent(p.id)}/schedule/cancel`,{method:"POST",body:"{}"});tampilkanToast("Jadwal donor dibatalkan");await layarPendonor()}catch(x){tampilkanToast(x.message,"gagal")}finally{selesai()}};
    if(jadwalAktif)return;
    siapkanKalender($("#formJadwal"));
    $("#formJadwal").onsubmit=async e=>{e.preventDefault();if(!$("#tanggalJadwal").value){tampilkanToast("Pilih tanggal booking terlebih dahulu","gagal");$("#tanggalJadwal-tampilan").focus();return}const selesai=kunciAksi(e.currentTarget);if(!selesai)return;try{await panggil(`/api/donors/${encodeURIComponent(p.id)}/schedule`,{method:"POST",body:JSON.stringify({tanggalJadwal:$("#tanggalJadwal").value})});tampilkanToast("Booking donor diajukan kepada DonorIn");await layarPendonor()}catch(x){tampilkanToast(x.message,"gagal")}finally{selesai()}};
    return;
  }
  const admin=peran==="ADMIN";
  const pengelolaPendonor=admin||peran==="PETUGAS_DONOR";
  const barisPendonor=d.pendonor.map(p=>{
    const sudahDonor=p.statusDonor==="SUDAH_DONOR";
    const sudahSkrining=p.statusSkrining==="SUDAH_SCREENING";
    return `<tr data-cari-pendonor="${amanHtml(`${p.id} ${p.nama} ${p.username||""}`.toLowerCase())}" data-status-donor="${amanHtml(p.statusDonor)}" data-status-skrining="${amanHtml(p.statusSkrining)}"><td data-label="Pendonor"><strong>${amanHtml(p.nama)}</strong><small>Username: ${amanHtml(p.username||"-")}</small><small>ID: ${amanHtml(p.id)}</small><small>HP: ${amanHtml(p.telepon)}</small></td><td data-label="Golongan">${amanHtml(p.golonganDarah?labelGolongan(p.golonganDarah):"Belum diisi")}</td><td data-label="Riwayat donor"><span>Terakhir: ${amanHtml(p.tanggalDonorTerakhir||"-")}</span><span>Jumlah: ${amanHtml(p.jumlahDonor)}</span></td><td data-label="Status donor"><span class="badge ${sudahDonor?"status-aman":"status-peringatan"}">${sudahDonor?"Sudah donor":"Belum donor"}</span></td><td data-label="Status skrining"><span class="badge ${sudahSkrining?"status-aman":"status-peringatan"}">${sudahSkrining?"Sudah skrining":"Belum skrining"}</span></td><td data-label="Tindakan"><div class="aksi"><button class="tombol" data-aksi-pendonor="skrining" data-id="${amanHtml(p.id)}">Skrining</button>${pengelolaPendonor?`<button class="tombol sekunder" data-aksi-pendonor="edit" data-id="${amanHtml(p.id)}">Lengkapi / Edit</button>`:""}${admin?`<button class="tombol sekunder" data-aksi-pendonor="hapus" data-id="${amanHtml(p.id)}">Hapus</button>`:""}</div></td></tr>`;
  }).join("");
  const ringkasanStatus=[
    ["Sudah donor",d.pendonor.filter(p=>p.statusDonor==="SUDAH_DONOR").length],
    ["Belum donor",d.pendonor.filter(p=>p.statusDonor==="BELUM_DONOR").length],
    ["Sudah skrining",d.pendonor.filter(p=>p.statusSkrining==="SUDAH_SCREENING").length],
    ["Belum skrining",d.pendonor.filter(p=>p.statusSkrining==="BELUM_SCREENING").length]
  ].map(([label,jumlah])=>`<article class="kartu kartu-status-pendonor"><h3>${amanHtml(label)}</h3><div class="stok-baris"><strong>${amanHtml(jumlah)}</strong></div></article>`).join("");
  const kartuHasil=pendonorBaru?`<article class="kartu hasil-pendaftaran"><h2>Pendonor berhasil didaftarkan</h2><p><b>Username login:</b> ${amanHtml(pendonorBaru.username)}</p><p><b>ID pendonor:</b> ${amanHtml(pendonorBaru.id)}</p><p><b>Kata sandi awal:</b> ${amanHtml(pendonorBaru.password)}</p><button id="mulaiSkriningPendonorBaru" class="tombol">Mulai skrining pendonor ini</button></article>`:"";
  $("#konten").innerHTML=`
    <h1 class="judul-halaman judul-data-pendonor">Data Pendonor</h1>${kartuHasil}
    <div class="kartu-grid statistik-pendonor">${ringkasanStatus}</div>
    <div class="grid-dua data-pendonor-layout">
      <article class="kartu data-pendonor-daftar">
        <div class="lapangan pencarian-pendonor"><label for="cariPendonor">Cari nama, ID, atau username pendonor</label><input id="cariPendonor" type="search" placeholder="Nama, ID, atau username"></div>
        <div class="filter-stok filter-pendonor">
          <div class="lapangan"><label for="filterStatusDonor">Filter status donor</label><select id="filterStatusDonor"><option value="" selected>Semua status donor</option><option value="SUDAH_DONOR">Sudah donor</option><option value="BELUM_DONOR">Belum donor</option></select></div>
          <div class="lapangan"><label for="filterStatusSkrining">Filter status skrining</label><select id="filterStatusSkrining"><option value="" selected>Semua status skrining</option><option value="SUDAH_SCREENING">Sudah skrining</option><option value="BELUM_SCREENING">Belum skrining</option></select></div>
        </div>
        <div class="tabel-wrap"><table class="tabel tabel-pendonor">
          <thead><tr><th>Pendonor</th><th>Golongan</th><th>Riwayat donor</th><th>Status donor</th><th>Status skrining</th><th>Tindakan</th></tr></thead>
          <tbody>${barisPendonor||'<tr><td colspan="6">Belum ada data pendonor.</td></tr>'}</tbody>
        </table><p id="pendonorTidakDitemukan" hidden>Tidak ada pendonor yang cocok.</p></div>
      </article>
      <article class="kartu data-pendonor-form"><h2>Daftarkan Pendonor</h2>
        <form id="formPendonor" class="grid-form">
          ${lapangan("nama","Nama","text","Nama lengkap")}
          ${lapangan("telepon","Nomor HP","tel","Nomor telepon Indonesia")}
          ${lapangan("tanggalLahir","Tanggal lahir","date","","",{maks:tanggalHariIni()})}
          ${lapangan("golonganDarah","Golongan darah","select","",golonganPilihan())}
          ${lapangan("beratKg","Berat (kg)","number","Berat dalam kilogram")}
          ${lapangan("alamat","Alamat","text","Alamat lengkap")}
          <div class="lapangan"><label for="passwordAwal">Kata sandi awal</label><input id="passwordAwal" name="password" type="password" minlength="8" autocomplete="new-password" placeholder="Minimal 8 karakter" required><small class="teks-bantu">Kata sandi ditentukan saat pendaftaran; tidak ada nilai bawaan.</small></div>
          <button class="tombol form-penuh">Simpan Pendonor</button>
        </form>
      </article>
    </div>
    <div id="formEditPendonor"></div>`;
  siapkanPaginasiTabel($("#konten"));
  siapkanLihatSandi($("#formPendonor"));
  if(pendonorBaru)$("#mulaiSkriningPendonorBaru").onclick=async event=>{const selesai=kunciAksi(event.currentTarget);if(!selesai)return;await bukaTab("Skrining dan Donasi",pendonorBaru.id);selesai()};
  const inputCariPendonor=$("#cariPendonor");
  const filterStatusDonor=$("#filterStatusDonor");
  const filterStatusSkrining=$("#filterStatusSkrining");
  let pewaktuCariPendonor;
  const terapkanFilterPendonor=()=>{
    const cari=inputCariPendonor.value.trim().toLowerCase();
    const statusDonor=filterStatusDonor.value,statusSkrining=filterStatusSkrining.value;
    const baris=$$("[data-cari-pendonor]");
    let terlihat=0;
    for(const item of baris){
      const cocok=item.dataset.cariPendonor.includes(cari)
        &&(!statusDonor||item.dataset.statusDonor===statusDonor)
        &&(!statusSkrining||item.dataset.statusSkrining===statusSkrining);
      item.dataset.filterMatch=String(cocok);
      item.hidden=!cocok;
      if(cocok)terlihat++;
    }
    const badan=baris[0]?.parentElement,halamanTabel=badan?paginasiTabel.get(badan):null;
    if(halamanTabel){halamanTabel.halaman=0;halamanTabel.render()}
    $("#pendonorTidakDitemukan").hidden=d.pendonor.length===0||terlihat>0;
  };
  inputCariPendonor.addEventListener("input",()=>{
    clearTimeout(pewaktuCariPendonor);
    pewaktuCariPendonor=setTimeout(()=>{
      if(!document.contains(inputCariPendonor))return;
      terapkanFilterPendonor();
    },250);
  });
  filterStatusDonor.addEventListener("change",terapkanFilterPendonor);
  filterStatusSkrining.addEventListener("change",terapkanFilterPendonor);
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
      const pilihanGolongan=pendonor.golonganDarah?golonganPilihan(pendonor.golonganDarah):`<option value="" disabled selected>Pilih golongan darah</option>${golonganPilihan()}`;
      wadah.innerHTML=`<article class="kartu"><h2>Lengkapi / Edit Pendonor ${amanHtml(pendonor.id)}</h2><form id="formEditPendonorData" class="grid-form"><div class="lapangan"><label for="editNama">Nama</label><input id="editNama" name="nama" value="${amanHtml(pendonor.nama)}" required></div><div class="lapangan"><label for="editUsername">Username pendonor (opsional)</label><input id="editUsername" name="username" value="${amanHtml(pendonor.username||"")}" minlength="3" maxlength="30" pattern="[A-Za-z0-9._-]{3,30}" placeholder="3-30 huruf, angka, titik, _ atau -"></div><div class="lapangan"><label for="editTelepon">Nomor HP</label><input id="editTelepon" name="telepon" type="tel" value="${amanHtml(pendonor.telepon)}" required></div><div class="lapangan"><label for="editGolonganDarah">Golongan darah</label><select id="editGolonganDarah" name="golonganDarah" required>${pilihanGolongan}</select></div><div class="lapangan"><label for="editBeratKg">Berat (kg)</label><input id="editBeratKg" name="beratKg" type="number" min="0.1" max="300" step="any" value="${amanHtml(pendonor.beratKg)}" required></div><div class="lapangan"><label for="editAlamat">Alamat</label><input id="editAlamat" name="alamat" value="${amanHtml(pendonor.alamat)}" required></div><div class="aksi" style="align-self:end"><button class="tombol">Simpan perubahan</button><button id="batalEditPendonor" class="tombol sekunder" type="button">Batal</button></div></form></article>`;
      $("#batalEditPendonor").onclick=()=>wadah.replaceChildren();
      $("#formEditPendonorData").onsubmit=async e=>{
        e.preventDefault();const selesaiEdit=kunciAksi(e.currentTarget);if(!selesaiEdit)return;
        try{const data=Object.fromEntries(new FormData(e.currentTarget).entries());if(!data.username)delete data.username;await panggil(`/api/donors/${encodeURIComponent(id)}`,{method:"PUT",body:JSON.stringify(data)});tampilkanToast("Data pendonor diperbarui");await layarPendonor()}
        catch(x){tampilkanToast(x.message,"gagal")}finally{selesaiEdit()}
      };
      wadah.scrollIntoView({behavior:"smooth",block:"start"});
    }catch(x){tampilkanToast(x.message,"gagal")}finally{selesai()}
  });
  siapkanDropdownTanggalLahir($("#formPendonor"));
  $("#formPendonor").onsubmit=async e=>{e.preventDefault();if(!$("#tanggalLahir").value){tampilkanToast("Pilih tanggal lahir terlebih dahulu","gagal");$("#tanggalLahir-tampilan").focus();return}const selesai=kunciAksi(e.currentTarget);if(!selesai)return;const b=Object.fromEntries(new FormData(e.target).entries());b.password=String(b.password||"");try{const p=await panggil("/api/donors",{method:"POST",body:JSON.stringify(b)});tampilkanToast(`Akun pendonor ${p.username} berhasil ditambahkan`);await layarPendonor({id:p.id,username:p.username,password:b.password})}catch(x){tampilkanToast(x.message,"gagal")}finally{selesai()}};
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
  const jadwalKosong=(d.jadwal||[]).length===0;
  $("#konten").innerHTML=`<h1 class="judul-halaman">Jadwal Donor</h1><article class="kartu"><div class="tabel-wrap"><table class="tabel"><thead><tr><th>Pendonor</th><th>Tanggal</th><th>Status</th><th>Catatan</th><th>Tindakan</th></tr></thead><tbody>${baris}</tbody></table></div>${jadwalKosong?'<div class="empty-state maskot-empty-wrapper"><div id="maskotJadwalKosong" class="maskot-empty-state" hidden></div><p>Belum ada jadwal. Jadwal akan muncul setelah pendonor mengajukan booking.</p></div>':""}</article>`;
  siapkanPaginasiTabel($("#konten"));
  if(jadwalKosong)tampilkanMaskotKosong($("#maskotJadwalKosong"));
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
  $("#konten").innerHTML=`
    <h1 class="judul-halaman">Skrining dan Donasi</h1>
    <div class="grid-dua grid-penuh"><article class="kartu">
      <h2>Pemeriksaan</h2>
      <div id="maskotSkrining" class="maskot-inline" hidden></div>
      <ol id="alurSkrining" class="stepper-skrining" data-tahap="1" aria-label="Tahapan skrining dan donasi">
        <li data-langkah="1" class="aktif"><span>1</span><span>Skrining</span></li>
        <li data-langkah="2"><span>2</span><span>Catat donasi</span></li>
      </ol>
      <form id="formSkrining" class="grid-form">
        <div class="lapangan form-penuh">
          <label for="cariPendonorSkrining">Cari pendonor (nama atau ID)</label>
          <input id="cariPendonorSkrining" type="search" placeholder="Nama atau ID pendonor">
          <label for="pendonorId">Pendonor</label>
          <select id="pendonorId" name="pendonorId" required><option value="" disabled selected>Pilih pendonor</option>${opsiPendonor}</select>
        </div>
        ${lapangan("beratKg","Berat (kg)","number","Berat dalam kilogram")}
        ${lapangan("hemoglobin","Hemoglobin (g/dL)","number","Nilai pemeriksaan")}
        ${lapangan("sistolik","Sistolik (mmHg)","number","Nilai pemeriksaan")}
        ${lapangan("diastolik","Diastolik (mmHg)","number","Nilai pemeriksaan")}
        ${pilihanYaTidak("punyaPenyakitMenular","Penyakit menular")}
        ${pilihanYaTidak("sedangSakit","Sedang sakit")}
        ${pilihanYaTidak("hamilAtauMenyusui","Hamil atau menyusui")}
        <p class="teks-bantu form-penuh">Rentang layak: Hb 12,5-17,0 g/dL; sistolik 90-160 mmHg; diastolik 60-100 mmHg; berat minimal 45 kg.</p>
        <div id="infoPendonorSkrining" class="ringkasan-jadwal form-penuh">Pilih pendonor untuk melihat informasi profil dan interval donor.</div>
        <button class="tombol form-penuh">Evaluasi kelayakan</button>
      </form>
      <div id="hasilSkrining" aria-live="polite"></div>
    </article></div>`;
  tampilMaskot($("#maskotSkrining"),"maskot-penasaran",{ukuran:"md"});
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
    info.innerHTML=`<b>${amanHtml(p.nama)} (${amanHtml(p.id)})</b><br>Golongan darah: ${amanHtml(p.golonganDarah?labelGolongan(p.golonganDarah):"Belum diisi")}<br>Donor terakhir: ${donorTerakhir}<br>Interval 56 hari: ${amanHtml(interval)}${p.golonganDarah?"":"<br>Lengkapi golongan darah melalui menu Data Pendonor sebelum skrining."}`;
  }
  function saringPendonor(){
    const teksCari=cari.value.trim().toLowerCase();
    const pilihanSebelumnya=pemilih.value;
    const cocok=pendonor.filter(p=>`${p.id} ${p.nama}`.toLowerCase().includes(teksCari));
    pemilih.innerHTML=`<option value="" disabled selected>${cocok.length?"Pilih pendonor":"Pendonor tidak ditemukan"}</option>${cocok.map(p=>`<option value="${amanHtml(p.id)}">${amanHtml(p.id)} • ${amanHtml(p.nama)}</option>`).join("")}`;
    if(cocok.some(p=>p.id===pilihanSebelumnya))pemilih.value=pilihanSebelumnya;
    perbaruiInfoPendonor();
  }
  let pewaktuCariSkrining;
  cari.addEventListener("input",()=>{
    clearTimeout(pewaktuCariSkrining);
    pewaktuCariSkrining=setTimeout(()=>{
      if(document.contains(cari))saringPendonor();
    },250);
  });
  pemilih.addEventListener("change",perbaruiInfoPendonor);
  perbaruiInfoPendonor();
  $("#formSkrining").onsubmit=async e=>{
    e.preventDefault();
    const pendonorDipilih=daftarPerId.get(pemilih.value);
    if(!pendonorDipilih?.golonganDarah){
      tampilkanToast("Lengkapi golongan darah pendonor melalui menu Data Pendonor sebelum skrining.","gagal");
      await bukaTab("Data Pendonor");
      return;
    }
    const selesai=kunciAksi(e.currentTarget);if(!selesai)return;
    const b=Object.fromEntries(new FormData(e.target).entries());
    b.punyaPenyakitMenular=b.punyaPenyakitMenular==="ya";
    b.sedangSakit=b.sedangSakit==="ya";
    b.hamilAtauMenyusui=b.hamilAtauMenyusui==="ya";
    try{
      const d=await panggil("/api/screening",{method:"POST",body:JSON.stringify(b)});
      const hasil=$("#hasilSkrining");
      if(!d.layak){
        hasil.innerHTML=`<article class="kartu status-kritis" style="margin-top:12px"><b>Belum layak donor</b><p>${amanHtml(d.pesan)}</p></article>`;
        return;
      }
      $("#alurSkrining").dataset.tahap="2";
      hasil.innerHTML=`<article class="kartu hasil-skrining-layak" style="margin-top:12px"><div id="maskotSkriningLayak" class="maskot-result" hidden></div><b class="status-aman">Lolos skrining awal</b><p>${amanHtml(d.pesan)}</p><p>Donasi baru dicatat setelah Anda menekan tombol berikut.</p><button id="catatDonasi" class="tombol">Konfirmasi dan catat donasi</button></article>`;
      tampilMaskot($("#maskotSkriningLayak"),"maskot-peduli",{ukuran:"md"});
      $("#catatDonasi").onclick=async event=>{
        const selesaiDonasi=kunciAksi(event.currentTarget);if(!selesaiDonasi)return;
        try{
          const dicatat=await panggil("/api/donations",{method:"POST",body:JSON.stringify(b)});
          if(dicatat.layak===false){
            hasil.innerHTML=`<article class="kartu status-kritis"><b>Donasi tidak dicatat</b><p>${amanHtml(dicatat.pesan)}</p></article>`;
            tampilkanToast(dicatat.pesan,"gagal");
            return;
          }
          $("#alurSkrining").dataset.tahap="3";
          hasil.innerHTML=`<article class="kartu status-aman"><b>Donasi berhasil dicatat</b><p>${amanHtml(dicatat.pesan)} • ${amanHtml(dicatat.idSesi)}</p></article>`;
          tampilkanToast(dicatat.pesan);
        }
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
  $("#konten").innerHTML=`<h1 class="judul-halaman">Stok Darah</h1><div class="aksi" style="margin-bottom:12px"><button id="ekspor" class="tombol">Ekspor CSV</button><button id="buang" class="tombol sekunder">Buang Kantong Kedaluwarsa</button></div><article class="kartu"><div class="filter-stok"><div class="lapangan"><label for="cariKantong">Cari ID kantong</label><input id="cariKantong" type="search" placeholder="BAG-0001"></div><div class="lapangan"><label for="filterGolongan">Golongan darah</label><select id="filterGolongan"><option value="" disabled selected>Semua golongan</option>${golonganPilihan()}</select></div><div class="lapangan"><label for="filterJenis">Jenis produk</label><select id="filterJenis"><option value="" disabled selected>Semua jenis</option><option value="PRC">${amanHtml(labelEnum("PRC"))}</option><option value="FFP">${amanHtml(labelEnum("FFP"))}</option></select></div><div class="lapangan"><label for="filterStatus">Status kantong</label><select id="filterStatus"><option value="" disabled selected>Semua status</option>${statusKantong.map(status=>`<option value="${amanHtml(status)}">${amanHtml(labelEnum(status))}</option>`).join("")}</select></div></div><section class="ringkasan-stok"><h2>Jumlah kantong berdasarkan status</h2><div class="ringkasan-stok-grid">${ringkasan}</div></section><div class="tabel-wrap"><table class="tabel"><thead><tr><th>ID Kantong</th><th>Nama Pendonor</th><th>Golongan</th><th>Jenis</th><th>Kedaluwarsa</th><th>Status</th><th>Tindakan</th></tr></thead><tbody id="barisStok"></tbody></table><p id="stokKosong" hidden>Tidak ada kantong yang sesuai dengan filter.</p></div><nav id="navigasiStok" class="navigasi-stok" aria-label="Navigasi halaman stok"><button id="stokSebelumnya" class="tombol sekunder" type="button">Sebelumnya</button><span id="halamanStok" aria-live="polite"></span><button id="stokBerikutnya" class="tombol sekunder" type="button">Berikutnya</button></nav></article>`;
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
    const baris=produkTersaring.slice(halaman*ukuranHalaman,(halaman+1)*ukuranHalaman).map(p=>{
      const aksi=p.status==="TERSEDIA"
        ?`<div class="aksi"><button class="tombol sekunder" type="button" data-aksi-cadangan="reserve" data-id-kantong="${amanHtml(p.idKantong)}">Cadangkan</button><button class="tombol sekunder" type="button" data-hapus-kantong="${amanHtml(p.idKantong)}">Hapus</button></div>`
        :p.status==="DICADANGKAN"
          ?`<div class="aksi"><button class="tombol sekunder" type="button" data-aksi-cadangan="release-reservation" data-id-kantong="${amanHtml(p.idKantong)}">Lepas cadangan</button><button class="tombol sekunder" type="button" data-hapus-kantong="${amanHtml(p.idKantong)}">Hapus</button></div>`
          :p.status==="KEDALUWARSA"||p.status==="DIBUANG"
            ?`<button class="tombol sekunder" type="button" data-hapus-kantong="${amanHtml(p.idKantong)}">Hapus</button>`
            :"—";
      return `<tr><td data-label="ID">${amanHtml(p.idKantong)}</td><td data-label="Nama pendonor">${amanHtml(p.namaPendonor||"-")}</td><td data-label="Golongan">${amanHtml(labelGolongan(p.golonganDarah))}</td><td data-label="Jenis">${amanHtml(labelEnum(p.jenisProduk))}</td><td data-label="Kedaluwarsa">${amanHtml(p.tanggalKedaluwarsa)}</td><td data-label="Status">${badgeStatus(p.status)}</td><td data-label="Tindakan">${aksi}</td></tr>`;
    }).join("");
    badanTabel.innerHTML=baris;
    badanTabel.querySelectorAll("[data-aksi-cadangan]").forEach(tombol=>{
      tombol.onclick=async event=>{
        const pemicu=event.currentTarget,selesai=kunciAksi(pemicu);
        if(!selesai)return;
        try{
          const cadangkan=pemicu.dataset.aksiCadangan==="reserve";
          const dikonfirmasi=await dialogKonfirmasi(cadangkan
            ?"Cadangkan kantong darah ini? Kantong tidak akan dipakai untuk distribusi otomatis."
            :"Lepaskan cadangan kantong darah ini?");
          if(!dikonfirmasi)return;
          const aksi=pemicu.dataset.aksiCadangan;
          const hasil=await panggil(`/api/stock/${encodeURIComponent(pemicu.dataset.idKantong)}/${aksi}`,{method:"POST",body:"{}"});
          tampilkanToast(hasil.pesan);
          await layarStok();
        }catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}
      };
    });
    badanTabel.querySelectorAll("[data-hapus-kantong]").forEach(tombol=>{
      tombol.onclick=async event=>{
        const pemicu=event.currentTarget,selesai=kunciAksi(pemicu);
        if(!selesai)return;
        try{
          const id=pemicu.dataset.hapusKantong;
          if(!await dialogKonfirmasi(`Hapus kantong darah ${id} secara manual? Tindakan ini tidak dapat dibatalkan.`))return;
          const hasil=await panggil(`/api/stock/${encodeURIComponent(id)}`,{method:"DELETE"});
          tampilkanToast(hasil.pesan);
          await layarStok();
        }catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}
      };
    });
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
    },250);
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
  const baris=(data.rumahSakit||[]).map(r=>`<tr><td data-label="ID">${amanHtml(r.idRumahSakit)}</td><td data-label="Nama">${amanHtml(r.nama)}</td><td data-label="Alamat">${amanHtml(r.alamat)}, ${amanHtml(r.kota)}</td><td data-label="Telepon">${amanHtml(r.telepon)}</td><td data-label="Penanggung jawab">${amanHtml(r.namaPenanggungJawab)}</td><td data-label="Status">${r.aktif?'<span class="badge status-aman">Aktif</span>':'<span class="badge status-kritis">Nonaktif</span>'}</td><td data-label="Tindakan"><div class="aksi"><button class="tombol sekunder" data-edit-rumah-sakit="${amanHtml(r.idRumahSakit)}">Edit</button><button class="tombol sekunder" data-toggle-rumah-sakit="${amanHtml(r.idRumahSakit)}">${r.aktif?"Nonaktifkan":"Aktifkan"}</button><button class="tombol sekunder" data-hapus-rumah-sakit="${amanHtml(r.idRumahSakit)}">Hapus</button></div></td></tr>`).join("");
  $("#konten").innerHTML=`<h1 class="judul-halaman">Rumah Sakit</h1><div class="grid-dua"><article class="kartu"><h2>Daftar Rumah Sakit</h2><div class="tabel-wrap"><table class="tabel"><thead><tr><th>ID</th><th>Nama</th><th>Alamat</th><th>Telepon</th><th>Penanggung jawab</th><th>Status</th><th>Tindakan</th></tr></thead><tbody>${baris||'<tr><td colspan="7">Belum ada data rumah sakit.</td></tr>'}</tbody></table></div></article><article class="kartu"><h2 id="judulFormRumahSakit">Tambah Rumah Sakit</h2><form id="formRumahSakit" class="grid-form"><input id="idRumahSakit" name="idRumahSakit" type="hidden">${lapangan("nama","Nama instansi","text","Nama rumah sakit")}${lapangan("alamat","Alamat","text","Alamat lengkap")}${lapangan("kota","Kota","text","Kota")}${lapangan("telepon","Nomor telepon","tel","Nomor telepon Indonesia")}${lapangan("namaPenanggungJawab","Nama penanggung jawab","text","Nama penanggung jawab")}<div class="aksi form-penuh"><button class="tombol">Simpan</button><button id="batalEditRumahSakit" class="tombol sekunder" type="button" hidden>Batal edit</button></div></form></article></div>`;
  siapkanPaginasiTabel($("#konten"));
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
    $("#kota").value=rumah.kota;
    $("#telepon").value=rumah.telepon;
    $("#namaPenanggungJawab").value=rumah.namaPenanggungJawab;
    $("#judulFormRumahSakit").textContent=`Edit Rumah Sakit ${rumah.idRumahSakit}`;
    $("#batalEditRumahSakit").hidden=false;
    selesai();
  });
  $$("[data-toggle-rumah-sakit]").forEach(tombol=>tombol.onclick=async event=>{
    const pemicu=event.currentTarget,selesai=kunciAksi(pemicu);if(!selesai)return;
    const rumah=(data.rumahSakit||[]).find(item=>item.idRumahSakit===pemicu.dataset.toggleRumahSakit);
    try{
      if(!rumah||!await dialogKonfirmasi(`${rumah.aktif?"Nonaktifkan":"Aktifkan"} rumah sakit ${rumah.nama}?`))return;
      await panggil(`/api/hospitals/${encodeURIComponent(rumah.idRumahSakit)}`,{
        method:"PUT",body:JSON.stringify({...rumah,aktif:!rumah.aktif})
      });
      tampilkanToast(`Rumah sakit ${rumah.aktif?"dinonaktifkan":"diaktifkan"}`);await layarRumahSakit();
    }catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}
  });
  $$("[data-hapus-rumah-sakit]").forEach(tombol=>tombol.onclick=async event=>{
    const pemicu=event.currentTarget,selesai=kunciAksi(pemicu);if(!selesai)return;
    const rumah=(data.rumahSakit||[]).find(item=>item.idRumahSakit===pemicu.dataset.hapusRumahSakit);
    try{
      if(!rumah||!await dialogKonfirmasi(
        `Hapus rumah sakit ${rumah.nama} secara permanen? Data yang masih memiliki pendonor, staf, atau permintaan tidak dapat dihapus.`
      ))return;
      const hasil=await panggil(`/api/hospitals/${encodeURIComponent(rumah.idRumahSakit)}`,{method:"DELETE"});
      tampilkanToast(hasil.pesan||"Rumah sakit berhasil dihapus");await layarRumahSakit();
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
      tampilkanToast(id?"Data rumah sakit diperbarui":`Rumah sakit ${respons.idRumahSakit||""} berhasil dibuat`);resetForm();await layarRumahSakit();
    }catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}
  };
}
async function layarStaf(){
  const [dataStaf,dataRumahSakit]=await Promise.all([panggil("/api/staff"),panggil("/api/hospitals")]);
  const rumahSakit=dataRumahSakit.rumahSakit||[];
  const rumahSakitPerId=new Map(rumahSakit.map(r=>[r.idRumahSakit,r.nama]));
  const labelPeran={ADMIN:"Pengelola",PETUGAS_DONOR:"Petugas Donor",PETUGAS_RS:"Petugas RS"};
  const baris=(dataStaf.staf||[]).map(s=>`<tr><td data-label="ID">${amanHtml(s.idStaf)}</td><td data-label="Nama">${amanHtml(s.nama)}</td><td data-label="Username">${amanHtml(s.username||"-")}</td><td data-label="Telepon">${amanHtml(s.telepon)}</td><td data-label="Tanggal lahir">${amanHtml(s.tanggalLahir)}</td><td data-label="Peran">${amanHtml(labelPeran[s.peran]||s.peran)}</td><td data-label="Rumah sakit">${amanHtml(rumahSakitPerId.get(s.idRumahSakit)||"-")}</td><td data-label="Kata sandi">${s.wajibGantiKataSandi?'<span class="badge status-peringatan">Wajib diganti</span>':'<span class="badge status-aman">Aktif</span>'}</td><td data-label="Tindakan"><div class="aksi"><button class="tombol sekunder" data-edit-staf="${amanHtml(s.idStaf)}">Edit / Reset Kata Sandi</button><button class="tombol sekunder" data-hapus-staf="${amanHtml(s.idStaf)}">Hapus</button></div></td></tr>`).join("");
  const pilihanRumahSakit='<option value="" disabled selected>Pilih rumah sakit</option>'+rumahSakit.filter(r=>r.aktif).map(r=>`<option value="${amanHtml(r.idRumahSakit)}">${amanHtml(r.nama)}</option>`).join("");
  $("#konten").innerHTML=`<h1 class="judul-halaman">Akun Staf</h1><p class="teks-bantu panduan-staf">Pengelola dapat membuat akun Pengelola, Petugas Donor, dan Petugas RS. Pendonor mendaftar sendiri dari halaman login.</p><div class="grid-dua"><article class="kartu"><h2>Daftar Staf</h2><div class="tabel-wrap"><table class="tabel"><thead><tr><th>ID</th><th>Nama</th><th>Username</th><th>Telepon</th><th>Tanggal lahir</th><th>Peran</th><th>Rumah sakit</th><th>Kata sandi</th><th>Tindakan</th></tr></thead><tbody>${baris||'<tr><td colspan="9">Belum ada akun staf.</td></tr>'}</tbody></table></div></article><article class="kartu"><h2 id="judulFormStaf">Buat Akun Staf</h2><form id="formStaf" class="grid-form"><input id="idStaf" type="hidden"><div class="lapangan"><label for="namaStaf">Nama lengkap</label><input id="namaStaf" name="nama" required minlength="2" autocomplete="name"></div><div class="lapangan"><label for="usernameStaf">Username</label><input id="usernameStaf" name="username" required minlength="3" maxlength="30" pattern="[A-Za-z0-9._-]{3,30}" autocomplete="username" placeholder="3-30 huruf, angka, titik, _ atau -"></div><div class="lapangan"><label for="teleponStaf">Nomor HP</label><input id="teleponStaf" name="telepon" type="tel" inputmode="tel" required placeholder="08xx atau +62 8xx" autocomplete="tel"></div>${lapangan("tanggalLahir","Tanggal lahir","date","","",{min:"1900-01-01",maks:tanggalMaksAdmin()})}${lapangan("peran","Peran","select","",'<option value="" disabled selected>Pilih peran</option><option value="PETUGAS_DONOR">Petugas Donor</option><option value="PETUGAS_RS">Petugas RS</option><option value="ADMIN">Pengelola</option>')}${lapangan("idRumahSakit","Rumah sakit","select","",pilihanRumahSakit)}<div class="lapangan"><label id="labelKataSandiStaf" for="kataSandiStaf">Kata sandi sementara (minimal 8 karakter)</label><input id="kataSandiStaf" name="password" type="password" minlength="8" autocomplete="new-password" required></div><label class="pilihan-centang"><input id="wajibGantiKataSandi" name="wajibGantiKataSandi" type="checkbox" checked><span>Wajib ganti kata sandi saat login pertama</span></label><div class="aksi form-penuh"><button class="tombol">Simpan Akun</button><button id="batalEditStaf" class="tombol sekunder" type="button" hidden>Batal edit</button></div></form></article></div>`;
  siapkanPaginasiTabel($("#konten"));
  siapkanLihatSandi($("#formStaf"));
  const form=$("#formStaf");
  const tanggalInput=$("#tanggalLahir");
  siapkanDropdownTanggalLahir(form);
  const bidangRumahSakit=$("#idRumahSakit").closest(".lapangan");
  const kataSandiInput=$("#kataSandiStaf"),wajibGanti=$("#wajibGantiKataSandi");
  const ubahTampilanRumahSakit=()=>{
    const wajib=$("#peran").value==="PETUGAS_RS";
    bidangRumahSakit.hidden=!wajib;$("#idRumahSakit").required=wajib;
    if(!wajib)$("#idRumahSakit").value="";
  };
  const ubahStatusCheckbox=()=>{wajibGanti.disabled=Boolean($("#idStaf").value)&&!kataSandiInput.value};
  $("#peran").addEventListener("change",ubahTampilanRumahSakit);
  kataSandiInput.addEventListener("input",ubahStatusCheckbox);
  const resetForm=()=>{
    $("#peran").disabled=false;
    form.reset();$("#idStaf").value="";$("#usernameStaf").required=true;
    $$("#peran option[data-edit-only]").forEach(option=>option.remove());
    $$("#idRumahSakit option[data-edit-only]").forEach(option=>option.remove());
    $("#judulFormStaf").textContent="Buat Akun Staf";
    $("#labelKataSandiStaf").textContent="Kata sandi sementara (minimal 8 karakter)";
    kataSandiInput.required=true;kataSandiInput.minLength=8;wajibGanti.disabled=false;
    $("#batalEditStaf").hidden=true;
    $("#peran").dispatchEvent(new Event("change",{bubbles:true}));
    $("#idRumahSakit").dispatchEvent(new Event("change",{bubbles:true}));
    ubahTampilanRumahSakit();
  };
  $("#batalEditStaf").onclick=resetForm;
  $$("[data-edit-staf]").forEach(tombol=>tombol.onclick=event=>{
    const selesai=kunciAksi(event.currentTarget);if(!selesai)return;
    const staf=(dataStaf.staf||[]).find(item=>item.idStaf===event.currentTarget.dataset.editStaf);
    if(!staf){selesai();return}
    $("#idStaf").value=staf.idStaf;
    $("#namaStaf").value=staf.nama;
    $("#usernameStaf").value=staf.username||"";
    $("#usernameStaf").required=false;
    $("#teleponStaf").value=staf.telepon;
    aturTanggalDropdown(form,staf.tanggalLahir);
    if(staf.peran==="ADMIN"&&!Array.from($("#peran").options).some(option=>option.value==="ADMIN")){
      const option=new Option("Pengelola","ADMIN");option.dataset.editOnly="true";$("#peran").add(option);
    }
    $("#peran").value=staf.peran;
    $("#peran").disabled=true;
    $("#peran").dispatchEvent(new Event("change",{bubbles:true}));
    if(staf.idRumahSakit&&!Array.from($("#idRumahSakit").options).some(option=>option.value===staf.idRumahSakit)){
      const rumah=rumahSakit.find(item=>item.idRumahSakit===staf.idRumahSakit);
      if(rumah){
        const option=new Option(`${rumah.nama} (nonaktif)`,rumah.idRumahSakit);
        option.dataset.editOnly="true";$("#idRumahSakit").add(option);
      }
    }
    $("#idRumahSakit").value=staf.idRumahSakit||"";
    $("#idRumahSakit").dispatchEvent(new Event("change",{bubbles:true}));
    $("#kataSandiStaf").value="";
    kataSandiInput.required=false;kataSandiInput.minLength=8;
    wajibGanti.checked=true;
    ubahStatusCheckbox();
    wajibGanti.checked=Boolean(staf.wajibGantiKataSandi);
    $("#labelKataSandiStaf").textContent="Kata sandi baru (opsional, minimal 8 karakter)";
    $("#judulFormStaf").textContent=`Edit Akun ${staf.idStaf}`;
    $("#batalEditStaf").hidden=false;ubahTampilanRumahSakit();
    selesai();
  });
  $$("[data-hapus-staf]").forEach(tombol=>tombol.onclick=async event=>{
    const pemicu=event.currentTarget,selesai=kunciAksi(pemicu);if(!selesai)return;
    try{
      const staf=(dataStaf.staf||[]).find(item=>item.idStaf===pemicu.dataset.hapusStaf);
      if(!staf)return;
      if(!await dialogKonfirmasi(`Hapus akun staf ${staf.nama} (${staf.username||staf.idStaf}) secara manual?`))return;
      const hasil=await panggil(`/api/staff/${encodeURIComponent(staf.idStaf)}`,{method:"DELETE"});
      tampilkanToast(hasil.pesan);
      await layarStaf();
    }catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}
  });
  form.onsubmit=async event=>{
    event.preventDefault();
    if(!tanggalInput.value){tampilkanToast("Pilih tanggal lahir staf","gagal");$("#tanggalLahir-tampilan").focus();return}
    const selesai=kunciAksi(form);if(!selesai)return;
    const dataForm=Object.fromEntries(new FormData(form).entries());
    const id=$("#idStaf").value;
    if(dataForm.peran!=="PETUGAS_RS")delete dataForm.idRumahSakit;
    if(id&&!dataForm.password)delete dataForm.password;
    if(!id||dataForm.password)dataForm.wajibGantiKataSandi=wajibGanti.checked;
    else delete dataForm.wajibGantiKataSandi;
    try{
      const hasil=await panggil(id?`/api/staff/${encodeURIComponent(id)}`:"/api/staff",{
        method:id?"PUT":"POST",body:JSON.stringify(dataForm)
      });
      tampilkanToast(id?`Data akun ${hasil.username} diperbarui`:`Akun ${hasil.username} berhasil dibuat. Gunakan username ini untuk login.`);
      resetForm();await layarStaf();
    }catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}
  };
  ubahTampilanRumahSakit();
}
async function layarPermintaan(){
  const [antrean,d]=await Promise.all([panggil("/api/requests/queue"),panggil("/api/requests")]);
  const posisi=new Map(antrean.antrean.map(r=>[r.idPermintaan,r]));
  const permintaanKosong=d.permintaan.length===0;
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
  $("#konten").innerHTML=`<h1 class="judul-halaman">Permintaan Rumah Sakit</h1><div class="grid-dua"><article class="kartu"><h2>Ajukan Permintaan</h2><form id="formPermintaan" class="grid-form">${lapangan("golonganDarah","Golongan darah","select","",golonganPilihan())}${lapangan("jenisProduk","Jenis produk","select","",`<option value="PRC">${amanHtml(labelEnum("PRC"))}</option><option value="FFP">${amanHtml(labelEnum("FFP"))}</option>`)}${lapangan("jumlah","Jumlah kantong","number","1")}${lapangan("prioritas","Prioritas","select","",`<option value="BIASA">${amanHtml(labelEnum("BIASA"))}</option><option value="DARURAT">${amanHtml(labelEnum("DARURAT"))}</option><option value="KRITIS">${amanHtml(labelEnum("KRITIS"))}</option>`)}${lapangan("catatanKlinis","Catatan klinis","text","Kebutuhan pasien")}<button class="tombol" style="grid-column:1/-1">Ajukan Permintaan</button></form></article><article class="kartu"><h2>Permintaan Rumah Sakit Saya</h2>${permintaanSaya}${permintaanKosong?'<div class="empty-state maskot-empty-wrapper"><div id="maskotPermintaanKosong" class="maskot-empty-state" hidden></div><p>Permintaan yang Anda ajukan akan tercatat di sini.</p></div>':""}</article><article class="kartu"><h2>Posisi Antrean Saya</h2>${posisiSaya}</article></div>`;
  if(permintaanKosong)tampilkanMaskotKosong($("#maskotPermintaanKosong"));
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
    const tombolHapus=r.status==="MENUNGGU"||r.status==="DITOLAK"
      ?`<button class="tombol sekunder" data-hapus-permintaan="${amanHtml(r.idPermintaan)}">Hapus</button>`
      :"";
    return `<tr><td data-label="#">${amanHtml(r.posisiAntrean)}</td><td data-label="Prioritas">${badgePrioritas(r.prioritas)}</td><td data-label="ID">${amanHtml(r.idPermintaan)}</td><td data-label="Rumah sakit">${amanHtml(r.rumahSakit)}</td><td data-label="Golongan">${amanHtml(labelGolongan(r.golonganDarah))}</td><td data-label="Jenis">${amanHtml(labelEnum(r.jenisProduk))}</td><td data-label="Terpenuhi/Jumlah">${amanHtml(r.jumlahTerpenuhi)}/${amanHtml(r.jumlah)}</td><td data-label="Status">${badgeStatus(r.status)}</td><td data-label="Stok">${statusStok}</td><td data-label="Tindakan"><div class="aksi"><button class="tombol" data-proses-permintaan="${amanHtml(r.idPermintaan)}">Proses otomatis</button><button class="tombol sekunder" data-manual-permintaan="${amanHtml(r.idPermintaan)}">Distribusi manual</button><button class="tombol sekunder" data-tolak-permintaan="${amanHtml(r.idPermintaan)}">Tolak</button>${tombolHapus}</div></td></tr>`;
  }).join("");
  const teratas=antrean.length>0;
  $("#konten").innerHTML=`<h1 class="judul-halaman">Antrean &amp; Distribusi</h1>${kartuHasil}<article class="kartu"><div class="aksi aksi-antrean"><h2>Antrean permintaan</h2><button id="prosesTeratas" class="tombol" ${teratas?"":"disabled"}>Proses teratas otomatis</button></div><div class="tabel-wrap"><table class="tabel"><thead><tr><th>Posisi (#)</th><th>Prioritas</th><th>ID</th><th>Rumah sakit</th><th>Golongan</th><th>Jenis</th><th>Terpenuhi/Jumlah</th><th>Status</th><th>Ketersediaan stok</th><th>Tindakan</th></tr></thead><tbody>${baris||'<tr><td colspan="10">Belum ada permintaan dalam antrean.</td></tr>'}</tbody></table></div></article>`;
  siapkanPaginasiTabel($("#konten"));
  async function bukaDistribusiManual(pemicu,idPermintaan){
    const selesai=kunciAksi(pemicu);if(!selesai)return;
    try{
      const permintaan=antrean.find(r=>r.idPermintaan===idPermintaan);
      if(!permintaan)throw new Error("Permintaan tidak lagi tersedia dalam antrean");
      const dataKantong=await panggil(`/api/distribution/requests/${encodeURIComponent(idPermintaan)}/candidates`);
      const kantong=dataKantong.kantong||[];
      const sisa=permintaan.jumlah-permintaan.jumlahTerpenuhi;
      const panel=document.createElement("article");
      panel.id="panelDistribusiManual";
      panel.className="kartu hasil-distribusi";
      const pilihan=kantong.map(p=>`<tr><td data-label="Pilih"><input type="checkbox" data-pilih-kantong value="${amanHtml(p.idKantong)}" aria-label="Pilih kantong ${amanHtml(p.idKantong)}"></td><td data-label="ID kantong">${amanHtml(p.idKantong)}</td><td data-label="Pendonor">${amanHtml(p.namaPendonor||"-")}</td><td data-label="Golongan">${amanHtml(labelGolongan(p.golonganDarah))}</td><td data-label="Jenis">${amanHtml(labelEnum(p.jenisProduk))}</td><td data-label="Kedaluwarsa">${amanHtml(p.tanggalKedaluwarsa)}</td></tr>`).join("");
      panel.innerHTML=`<h2>Distribusi manual — ${amanHtml(permintaan.idPermintaan)}</h2><p>${amanHtml(permintaan.rumahSakit)} meminta ${amanHtml(labelGolongan(permintaan.golonganDarah))} ${amanHtml(labelEnum(permintaan.jenisProduk))}. Pilih 1–${amanHtml(sisa)} kantong yang akan disalurkan. Distribusi sebagian diperbolehkan.</p><div class="tabel-wrap"><table class="tabel"><thead><tr><th>Pilih</th><th>ID kantong</th><th>Pendonor</th><th>Golongan</th><th>Jenis</th><th>Kedaluwarsa</th></tr></thead><tbody>${pilihan||'<tr><td colspan="6">Tidak ada kantong tersedia yang kompatibel dengan permintaan ini.</td></tr>'}</tbody></table></div><form id="formDistribusiManual"><p id="jumlahKantongTerpilih" aria-live="polite">Terpilih 0 kantong.</p><div class="aksi"><button class="tombol" type="submit" ${kantong.length?"":"disabled"}>Distribusikan pilihan</button><button class="tombol sekunder" type="button" id="batalDistribusiManual">Batal</button></div></form>`;
      $("#panelDistribusiManual")?.remove();
      $("#konten").append(panel);
      const checkbox= $$("[data-pilih-kantong]",panel);
      const tombolSubmit=$("button[type=submit]",panel);
      const perbaruiPilihan=()=>{
        const jumlah=checkbox.filter(input=>input.checked).length;
        $("#jumlahKantongTerpilih",panel).textContent=`Terpilih ${jumlah} kantong (maksimal ${sisa}).`;
        for(const input of checkbox)input.disabled=!input.checked&&jumlah>=sisa;
        tombolSubmit.disabled=jumlah===0;
      };
      checkbox.forEach(input=>input.addEventListener("change",perbaruiPilihan));
      perbaruiPilihan();
      $("#batalDistribusiManual",panel).onclick=()=>panel.remove();
      $("#formDistribusiManual",panel).onsubmit=async event=>{
        event.preventDefault();
        const selesaiDistribusi=kunciAksi(tombolSubmit);if(!selesaiDistribusi)return;
        try{
          const idKantong=checkbox.filter(input=>input.checked).map(input=>input.value);
          const hasil=await panggil("/api/distribution/process",{
            method:"POST",body:JSON.stringify({idPermintaan,idKantong})
          });
          tampilkanToast(`Permintaan ${hasil.idPermintaan} diproses dengan kantong pilihan`);
          await layarAntreanDistribusi(hasil);
        }catch(e){tampilkanToast(e.message,"gagal")}finally{selesaiDistribusi()}
      };
      panel.scrollIntoView({behavior:"smooth",block:"start"});
    }catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}
  }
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
  $$("[data-manual-permintaan]").forEach(tombol=>tombol.onclick=event=>
    bukaDistribusiManual(event.currentTarget,event.currentTarget.dataset.manualPermintaan));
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
  $$("[data-hapus-permintaan]").forEach(tombol=>tombol.onclick=async event=>{
    const pemicu=event.currentTarget,selesai=kunciAksi(pemicu);if(!selesai)return;
    try{
      const id=pemicu.dataset.hapusPermintaan;
      if(!await dialogKonfirmasi(`Hapus permintaan ${id} secara manual? Tindakan ini tidak dapat dibatalkan.`))return;
      const hasil=await panggil(`/api/requests/${encodeURIComponent(id)}`,{method:"DELETE"});
      tampilkanToast(hasil.pesan);
      await layarAntreanDistribusi();
    }catch(e){tampilkanToast(e.message,"gagal")}finally{selesai()}
  });
}
function tujuanJejakPendonor(r){
  if(r.namaRumahSakit){
    const kota=r.kota?`, ${amanHtml(r.kota)}`:"";
    const waktu=r.waktuDistribusi?` • ${amanHtml(r.waktuDistribusi)}`:"";
    return `Disalurkan ke ${amanHtml(r.namaRumahSakit)}${kota}${waktu}`;
  }
  if(r.status==="DICADANGKAN")return "Dicadangkan; tujuan rumah sakit belum tercatat.";
  if(r.status==="TERSEDIA")return "Masih tersedia; belum disalurkan.";
  if(r.status==="KEDALUWARSA")return "Kedaluwarsa; tidak disalurkan.";
  if(r.status==="DIBUANG")return "Dibuang; tidak disalurkan.";
  return "Tujuan rumah sakit belum tercatat.";
}
async function layarRiwayat(jenis="donation"){
  const bolehRiwayatDonasi=peran==="ADMIN"||peran==="PETUGAS_DONOR"||peran==="PENDONOR";
  const bolehRiwayatDistribusi=peran==="ADMIN"||peran==="PETUGAS_DONOR"||peran==="PETUGAS_RS"||peran==="PENDONOR";
  if(jenis==="donation"&&!bolehRiwayatDonasi)jenis="distribution";
  if(jenis==="distribution"&&!bolehRiwayatDistribusi)jenis="donation";
  const d=await panggil(`/api/history?type=${jenis}`);
  const riwayatKosong=d.riwayat.length===0;
  const jejakPendonor=jenis==="distribution"&&peran==="PENDONOR";
  const catatan=d.riwayat.map(r=>jenis==="donation"
    ?`<li>${amanHtml(r.idSesi)} • ${amanHtml(r.tanggalSesi)} • ${amanHtml(r.pendonor)} (${amanHtml(r.idPendonor)})</li>`
    :jejakPendonor
      ?`<li><strong>${amanHtml(r.idKantong)}</strong> • Donasi ${amanHtml(r.tanggalDonasi)} • ${amanHtml(labelGolongan(r.golonganDarah))} ${amanHtml(labelEnum(r.jenisProduk))} • ${amanHtml(r.volumeMl)} ml • ${badgeStatus(r.status)}<br>${tujuanJejakPendonor(r)}</li>`
      :`<li>${amanHtml(r.waktuDistribusi)} • ${amanHtml(r.idKantong)} • Permintaan ${amanHtml(r.idPermintaan)} • ${amanHtml(labelGolongan(r.golonganDarah))} ${amanHtml(labelEnum(r.jenisProduk))}</li>`).join("");
  const tombolDonasi=bolehRiwayatDonasi?`<button class="tombol ${jenis==="donation"?"":"sekunder"}" id="riwayatDonasi">Riwayat Donasi</button>`:"";
  const tombolDistribusi=bolehRiwayatDistribusi?`<button class="tombol ${jenis==="distribution"?"":"sekunder"}" id="riwayatDistribusi">${peran==="PENDONOR"?"Tujuan Donasi Saya":"Riwayat Distribusi"}</button>`:"";
  const pesanKosong=jejakPendonor
    ?"Belum ada kantong dari donasi Anda. Status dan tujuan rumah sakit akan tampil di sini setelah kantong diproses atau disalurkan."
    :"Riwayat akan muncul setelah aktivitas donor atau distribusi tercatat.";
  $("#konten").innerHTML=`<h1 class="judul-halaman">Riwayat/Laporan</h1><div class="aksi" style="margin-bottom:12px">${tombolDonasi}${tombolDistribusi}</div><article class="kartu"><ul class="peringatan-daftar">${catatan}</ul>${riwayatKosong?`<div class="empty-state maskot-empty-wrapper"><div id="maskotRiwayatKosong" class="maskot-empty-state" hidden></div><p>${amanHtml(pesanKosong)}</p></div>`:'<div id="maskotRiwayat" class="maskot-inline" hidden></div>'}</article>`;
  if(riwayatKosong)tampilkanMaskotKosong($("#maskotRiwayatKosong"));
  else tampilMaskot($("#maskotRiwayat"),"maskot-peduli",{ukuran:"md"});
  if(bolehRiwayatDonasi)$("#riwayatDonasi").onclick=()=>layarRiwayat("donation");
  if(bolehRiwayatDistribusi)$("#riwayatDistribusi").onclick=()=>layarRiwayat("distribution");
}
function lapangan(nama,label,tipe="",placeholder="",pilihan="",batas={}){
  if(pilihan)return `<div class="lapangan"><label for="${nama}">${label}</label><select id="${nama}" name="${nama}" required>${pilihan}</select></div>`;
  if(tipe==="date"){
    const min=batas.min||(nama==="tanggalLahir"?"1900-01-01":""),maks=batas.maks||(nama==="tanggalLahir"?tanggalHariIni():"");
    if(nama==="tanggalLahir"){
      return `<div class="lapangan pemilih-tanggal-lahir" data-min="${amanHtml(min)}" data-maks="${amanHtml(maks)}"><label for="${nama}-tampilan">${label}</label><div class="tanggal-dropdown">
        <select id="${nama}-tampilan" data-tanggal-bagian="hari" aria-label="Tanggal lahir, tanggal" required><option value="" disabled selected>Tgl</option></select>
        <select data-tanggal-bagian="bulan" aria-label="Tanggal lahir, bulan" required><option value="" disabled selected>Bulan</option></select>
        <select data-tanggal-bagian="tahun" aria-label="Tanggal lahir, tahun" required><option value="" disabled selected>Tahun</option></select>
        <input id="${nama}" name="${nama}" type="hidden" data-tanggal-nilai>
      </div></div>`;
    }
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
function tanggalMaksBooking(){
  const hari=new Date();
  hari.setDate(hari.getDate()+MAKS_HARI_BOOKING);
  return `${hari.getFullYear()}-${String(hari.getMonth()+1).padStart(2,"0")}-${String(hari.getDate()).padStart(2,"0")}`;
}
function tanggalMaksAdmin(){
  const hari=tanggalBatasUsia(17);
  return `${hari.getFullYear()}-${String(hari.getMonth()+1).padStart(2,"0")}-${String(hari.getDate()).padStart(2,"0")}`;
}
function tanggalMinUsiaPendonor(){
  const hari=tanggalBatasUsia(60);
  return `${hari.getFullYear()}-${String(hari.getMonth()+1).padStart(2,"0")}-${String(hari.getDate()).padStart(2,"0")}`;
}
function tanggalBatasUsia(usia){
  const hari=new Date();
  const bulan=hari.getMonth();
  hari.setFullYear(hari.getFullYear()-usia);
  if(hari.getMonth()!==bulan)hari.setDate(0);
  return hari;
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
  return nilai===0?"status-habis":nilai<5?"status-kritis":"status-aman";
}
function animasiAngkaStok(){
  const angka=$$("[data-count]",$("#konten"));
  if(window.matchMedia("(prefers-reduced-motion: reduce)").matches){
    for(const elemen of angka)elemen.textContent=elemen.dataset.count;
    return;
  }
  for(const elemen of angka){
    const akhir=Number(elemen.dataset.count);
    if(!Number.isFinite(akhir)||akhir<=0){elemen.textContent=String(akhir);continue}
    const mulai=performance.now();
    const bingkai=waktu=>{
      const progress=Math.min((waktu-mulai)/260,1);
      elemen.textContent=String(Math.round(akhir*(1-Math.pow(1-progress,3))));
      if(progress<1)requestAnimationFrame(bingkai);
    };
    requestAnimationFrame(bingkai);
  }
}
function siapkanDropdownTanggalLahir(konteks){
  const namaBulan=Array.from({length:12},(_,indeks)=>
    new Intl.DateTimeFormat("id-ID",{month:"long"}).format(new Date(2024,indeks,1))
  );
  for(const pembungkus of $$(".pemilih-tanggal-lahir",konteks)){
    const hari=$('[data-tanggal-bagian="hari"]',pembungkus);
    const bulan=$('[data-tanggal-bagian="bulan"]',pembungkus);
    const tahun=$('[data-tanggal-bagian="tahun"]',pembungkus);
    const nilai=$("[data-tanggal-nilai]",pembungkus);
    const batasMin=pembungkus.dataset.min||"1900-01-01";
    const batasMaks=pembungkus.dataset.maks||tanggalHariIni();
    const tahunMin=Number(batasMin.slice(0,4));
    const tahunMaks=Number(batasMaks.slice(0,4));
    tahun.innerHTML='<option value="" disabled selected>Tahun</option>'+Array.from(
      {length:tahunMaks-tahunMin+1},(_,indeks)=>tahunMaks-indeks
    ).map(angka=>`<option value="${angka}">${angka}</option>`).join("");
    bulan.innerHTML='<option value="" disabled selected>Bulan</option>'+namaBulan.map((nama,indeks)=>
      `<option value="${indeks+1}">${nama}</option>`
    ).join("");

    const perbaruiBulan=()=>{
      const tahunPilih=Number(tahun.value);
      for(const pilihan of Array.from(bulan.options).slice(1)){
        const kunci=`${tahunPilih}-${String(pilihan.value).padStart(2,"0")}`;
        pilihan.disabled=Boolean(tahunPilih&&
          ((batasMin&&kunci<batasMin.slice(0,7))||(batasMaks&&kunci>batasMaks.slice(0,7)))
        );
      }
      if(bulan.selectedOptions[0]?.disabled)bulan.value="";
    };
    const perbaruiHari=()=>{
      const hariSebelum=hari.value;
      const tahunPilih=Number(tahun.value),bulanPilih=Number(bulan.value);
      const jumlahHari=tahunPilih&&bulanPilih?new Date(tahunPilih,bulanPilih,0).getDate():31;
      hari.innerHTML='<option value="" disabled selected>Tgl</option>'+Array.from(
        {length:jumlahHari},(_,indeks)=>indeks+1
      ).map(angka=>{
        const iso=`${tahunPilih||"0000"}-${String(bulanPilih||1).padStart(2,"0")}-${String(angka).padStart(2,"0")}`;
        const nonaktif=!tahunPilih||!bulanPilih||(batasMin&&iso<batasMin)||(batasMaks&&iso>batasMaks);
        return `<option value="${angka}" ${nonaktif?"disabled":""}>${angka}</option>`;
      }).join("");
      if(hariSebelum&&!Array.from(hari.options).some(option=>option.value===hariSebelum&&!option.disabled))
        hari.value="";
      else if(hariSebelum)hari.value=hariSebelum;
    };
    const perbaruiNilai=()=>{
      if(hari.value&&bulan.value&&tahun.value){
        const iso=`${tahun.value}-${String(bulan.value).padStart(2,"0")}-${String(hari.value).padStart(2,"0")}`;
        nilai.value=iso>=batasMin&&iso<=batasMaks?iso:"";
      }else nilai.value="";
      nilai.dispatchEvent(new Event("input",{bubbles:true}));
      nilai.dispatchEvent(new Event("change",{bubbles:true}));
    };
    tahun.addEventListener("change",()=>{perbaruiBulan();perbaruiHari();perbaruiNilai()});
    bulan.addEventListener("change",()=>{perbaruiHari();perbaruiNilai()});
    hari.addEventListener("change",perbaruiNilai);
    perbaruiBulan();perbaruiHari();
    if(nilai.value){
      const [tahunAwal,bulanAwal,hariAwal]=nilai.value.split("-");
      tahun.value=tahunAwal;perbaruiBulan();
      bulan.value=String(Number(bulanAwal));perbaruiHari();
      hari.value=String(Number(hariAwal));
    }
    perbaruiNilai();
  }
}
function aturTanggalDropdown(konteks,iso){
  const pembungkus=$(".pemilih-tanggal-lahir",konteks);
  if(!pembungkus)return;
  const [tahun,bulan,hari]=String(iso).split("-");
  const pilihTahun=$('[data-tanggal-bagian="tahun"]',pembungkus);
  const pilihBulan=$('[data-tanggal-bagian="bulan"]',pembungkus);
  const pilihHari=$('[data-tanggal-bagian="hari"]',pembungkus);
  pilihTahun.value=tahun;
  pilihTahun.dispatchEvent(new Event("change",{bubbles:true}));
  pilihBulan.value=String(Number(bulan));
  pilihBulan.dispatchEvent(new Event("change",{bubbles:true}));
  pilihHari.value=String(Number(hari));
  pilihHari.dispatchEvent(new Event("change",{bubbles:true}));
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
    let hariAwal=nilai.value||tanggalHariIni();
    if(batasMin&&hariAwal<batasMin)hariAwal=batasMin;
    if(batasMaks&&hariAwal>batasMaks)hariAwal=batasMaks;
    const tanggalAwal=new Date(`${hariAwal}T12:00:00`);
    let tahun=tanggalAwal.getFullYear();
    let bulan=tanggalAwal.getMonth();
    const namaBulan=Array.from({length:12},(_,indeks)=>new Intl.DateTimeFormat("id-ID",{month:"long"}).format(new Date(2024,indeks,1)));
    const tahunIni=new Date().getFullYear();
    const tahunMin=batasMin?Number(batasMin.slice(0,4)):tahunIni-100;
    const tahunMaks=batasMaks?Number(batasMaks.slice(0,4)):tahunIni+50;
    pilihanBulan.innerHTML=namaBulan.map((nama,indeks)=>
      `<option value="${indeks}">${nama}</option>`
    ).join("");
    pilihanTahun.innerHTML=Array.from(
      {length:tahunMaks-tahunMin+1},(_,indeks)=>tahunMin+indeks
    ).map(angka=>`<option value="${angka}">${angka}</option>`).join("");

    function renderKalendar(){
      pilihanBulan.value=String(bulan);
      pilihanTahun.value=String(tahun);
      for(const pilihan of Array.from(pilihanBulan.options)){
        const kunciBulan=`${tahun}-${String(Number(pilihan.value)+1).padStart(2,"0")}`;
        pilihan.disabled=(batasMin&&kunciBulan<batasMin.slice(0,7))||
          (batasMaks&&kunciBulan>batasMaks.slice(0,7));
      }
      if(pilihanBulan.selectedOptions[0]?.disabled){
        const pertamaTersedia=Array.from(pilihanBulan.options).find(pilihan=>!pilihan.disabled);
        if(pertamaTersedia){bulan=Number(pertamaTersedia.value);pilihanBulan.value=pertamaTersedia.value}
      }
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
function siapkanLihatSandi(konteks){
  for(const masukan of $$('input[type="password"]',konteks)){
    if(masukan.dataset.lihatSandi==="siap")continue;
    const lapanganSandi=masukan.closest(".lapangan");
    if(!lapanganSandi)continue;
    const pembungkus=document.createElement("div");
    pembungkus.className="masukan-sandi";
    const tombol=document.createElement("button");
    tombol.className="tombol-lihat-sandi";
    tombol.type="button";
    tombol.setAttribute("aria-controls",masukan.id);
    tombol.setAttribute("aria-label","Tampilkan kata sandi");
    tombol.setAttribute("aria-pressed","false");
    tombol.innerHTML='<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12Z"/><circle cx="12" cy="12" r="3"/></svg>';
    masukan.dataset.lihatSandi="siap";
    lapanganSandi.insertBefore(pembungkus,masukan);
    pembungkus.append(masukan,tombol);
    tombol.addEventListener("click",()=>{
      const tampilkan=masukan.type==="password";
      masukan.type=tampilkan?"text":"password";
      tombol.setAttribute("aria-label",tampilkan?"Sembunyikan kata sandi":"Tampilkan kata sandi");
      tombol.setAttribute("aria-pressed",String(tampilkan));
      tombol.innerHTML=tampilkan
        ?'<svg viewBox="0 0 24 24" aria-hidden="true"><path d="m3 3 18 18M10.6 10.6a2 2 0 0 0 2.8 2.8"/><path d="M9.9 5.2A10.7 10.7 0 0 1 12 5c6.4 0 10 7 10 7a17 17 0 0 1-3.1 3.8M6.2 6.2C3.5 8 2 12 2 12s3.6 7 10 7c1.4 0 2.7-.3 3.8-.8"/></svg>'
        :'<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12Z"/><circle cx="12" cy="12" r="3"/></svg>';
    });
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
  t.className="toast tampil "+(jenis==="gagal"?"status-kritis":"status-aman");
  const teks=document.createElement("span");teks.className="toast-pesan";teks.textContent=pesan;
  t.replaceChildren(teks);
  if(jenis!=="gagal"){
    const wadahMaskot=document.createElement("span");
    t.append(wadahMaskot);
    tampilMaskot(wadahMaskot,"maskot-senang",{ukuran:"sm",interaktif:false,toast:true});
  }
  pengaturToast=setTimeout(()=>{t.className="toast";t.replaceChildren()},3000);
}
function tampilkanMaskotKosong(wadah){
  if(!wadah)return;
  tampilMaskot(wadah,"maskot-tunjuk",{ukuran:"lg"});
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
function ikonNavigasi(namaTab){
  const ikon={
    "Dasbor":'<rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/><rect x="14" y="14" width="7" height="7" rx="1"/>',
    "Data Pendonor":'<circle cx="12" cy="8" r="3.5"/><path d="M4.5 20a7.5 7.5 0 0 1 15 0"/>',
    "Profil & Jadwal Saya":'<circle cx="12" cy="8" r="3.5"/><path d="M4.5 20a7.5 7.5 0 0 1 15 0"/>',
    "Jadwal Donor":'<rect x="3" y="5" width="18" height="16" rx="2"/><path d="M16 3v4M8 3v4M3 10h18"/>',
    "Skrining dan Donasi":'<path d="M12 3v18M3 12h18"/><circle cx="12" cy="12" r="9"/>',
    "Stok Darah":'<path d="M12 3s6 7 6 12a6 6 0 0 1-12 0c0-5 6-12 6-12Z"/>',
    "Rumah Sakit":'<path d="M3 21h18M5 21V5h14v16M9 9h2m2 0h2m-6 4h2m2 0h2m-6 4h2m2 0h2M10 5V3h4v2"/>',
    "Akun Staf":'<circle cx="9" cy="8" r="3"/><path d="M3 20a6 6 0 0 1 12 0m1-9a3 3 0 1 0 0-6m1 9a5 5 0 0 1 4 5"/>',
    "Antrean & Distribusi":'<path d="M8 4H5v17h14V4h-3M9 3h6v4H9zM8 12h8m-8 4h8"/>',
    "Permintaan Rumah Sakit":'<path d="M6 3h9l4 4v14H6zM15 3v5h5M9 12h6m-6 4h6"/>',
    "Riwayat/Laporan":'<path d="M4 19V5m0 14h17M8 16l3-4 3 2 5-7"/>'
  };
  return `<svg viewBox="0 0 24 24" aria-hidden="true">${ikon[namaTab]||ikon["Dasbor"]}</svg>`;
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
