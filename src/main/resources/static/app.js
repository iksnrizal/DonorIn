const $=(q,p=document)=>p.querySelector(q);const $$=(q,p=document)=>[...p.querySelectorAll(q)];
let token=sessionStorage.getItem("donorin.token")||null,peran=sessionStorage.getItem("donorin.peran")||"",nama="",menu=[],tabAktif="Dasbor";
const tokenKey="donorin.token";

async function panggil(endpoint,options={}){
  options.headers={"Content-Type":"application/json",...(options.headers||{})};
  if(token)options.headers.Authorization="Bearer "+token;
  const r=await fetch(endpoint,options);const tipe=r.headers.get("content-type")||"";
  if(tipe.includes("text/csv"))return {unduhan:await r.text()};
  const d=tipe.includes("json")?await r.json():{};
  if(!r.ok)throw new Error(d.pesan||"Permintaan gagal");
  return d;
}
function tampilanMasuk(){
  tabAktif="Masuk";document.body.innerHTML=`<main class="login-sampul"><section class="login-kartu kaca" aria-labelledby="judulMasuk">
    <div class="merek"><img class="logo" src="/ikon.svg" alt=""><b>Donor<span>In</span></b></div><p class="tagline">Setetes Darah, Sejuta Harapan.</p>
    <h1 id="judulMasuk" class="judul-halaman">Masuk ke DonorIn</h1><form id="formMasuk" class="grid-form">
      <div class="lapangan"><label for="id">ID pengguna</label><input id="id" name="id" required autocomplete="username" placeholder="STF-0001"></div>
      <div class="lapangan"><label for="password">Kata sandi</label><input id="password" name="password" required type="password" autocomplete="current-password"></div>
      <button class="tombol" type="submit" style="grid-column:1/-1">Masuk</button>
    </form></section></main><div id="toast" class="toast" role="status"></div>`;
  $("#formMasuk").addEventListener("submit",async e=>{e.preventDefault();});
  $("#formMasuk").onsubmit=async e=>{e.preventDefault();try{const d=await panggil("/api/login",{method:"POST",body:JSON.stringify({id:$("#id").value,password:$("#password").value})});token=d.token;sessionStorage.setItem(tokenKey,token);sessionStorage.setItem("donorin.peran",d.peran);nama=d.nama;peran=d.peran;menu=d.menu;mulaiAplikasi();tampilkanToast("Berhasil masuk")}catch(x){tampilkanToast(x.message,"gagal")}};
}
function mulaiAplikasi(){
  document.body.innerHTML=`<div class="blob satu"></div><div class="blob dua"></div><div class="blob tiga"></div><div class="lapisan">
    <nav class="tab-atas kaca" aria-label="Navigasi utama"><div class="merek"><img class="logo" src="/ikon.svg" alt=""><b>Donor<span>In</span></b></div><div id="tabDaftar" class="tab-daftar"></div><button id="tombolKeluar" class="keluar">Keluar</button></nav>
    <section id="konten" aria-live="polite"></section></div><div id="toast" class="toast" role="status"></div>`;
  const pilihan={"ADMIN":["Dasbor","Data Pendonor","Screening dan Donasi","Stok Darah","Permintaan Rumah Sakit","Distribusi","Riwayat/Laporan"],
    "PETUGAS_DONOR":["Dasbor","Data Pendonor","Screening dan Donasi","Riwayat/Laporan"],
    "PENDONOR":["Data Pendonor","Riwayat/Laporan"],"PETUGAS_RS":["Permintaan Rumah Sakit","Riwayat/Laporan"]}[peran]||[];
  for(const namaTab of pilihan){const b=document.createElement("button");b.className="tab-tombol";b.textContent=namaTab;b.onclick=()=>bukaTab(namaTab);$("#tabDaftar").append(b)}
  $("#tombolKeluar").onclick=()=>{sessionStorage.removeItem(tokenKey);token=null;tampilanMasuk()};
  bukaTab(pilihan[0]||"Riwayat/Laporan");
}
async function bukaTab(namaTab){
  tabAktif=namaTab;$$(".tab-tombol").forEach(b=>b.classList.toggle("aktif",b.textContent===namaTab));
  const konten=$("#konten");konten.innerHTML=`<h1 class="judul-halaman">${namaTab}</h1><div class="kartu-grid">${'<div class="kartu skeleton"></div>'.repeat(4)}</div>`;
  try{if(namaTab==="Dasbor")await layarDasbor();if(namaTab==="Data Pendonor")await layarPendonor();if(namaTab==="Screening dan Donasi")layarSkrining();if(namaTab==="Stok Darah")await layarStok();if(namaTab==="Permintaan Rumah Sakit")await layarPermintaan();if(namaTab==="Distribusi")await layarDistribusi();if(namaTab==="Riwayat/Laporan")await layarRiwayat()}
  catch(e){tampilkanToast(e.message,"gagal");konten.insertAdjacentHTML("beforeend",`<div class="kartu">${e.message}</div>`)}
}
async function layarDasbor(){
  const d=await panggil("/api/dashboard");let kartu="";
  for(const g of Object.keys(d.rekap)){const prc=d.rekap[g].PRC||0,ffp=d.rekap[g].FFP||0,status=Math.min(prc,ffp)<5?"status-kritis":(prc<10||ffp<10?"status-peringatan":"status-aman");kartu+=`<article class="kartu kartu-stok"><h3>${g.replace("_"," ")}</h3><div class="stok-baris"><div><span>PRC</span><strong class="${status}"> ${prc}</strong></div><div><span>FFP</span><strong class="${status}"> ${ffp}</strong></div></div></article>`}
  $("#konten").innerHTML=`<h1 class="judul-halaman">Dashboard</h1><div class="kartu-grid">${kartu}</div><div class="grid-dua" style="margin-top:16px"><article class="kartu"><h2>Rekap Peringatan</h2><ul class="peringatan-daftar">${(d.alerts||[]).map(x=>`<li class="${x.includes("hanya 0")?"status-kritis":"status-peringatan"}">${x}</li>`).join("")||"<li>Belum ada peringatan stok.</li>"}</ul></article><article class="kartu"><h2>Mendekati Kedaluwarsa</h2><ul class="peringatan-daftar">${(d.mendekatiKedaluwarsa||[]).map(p=>`<li>${p.idKantong} • ${p.golonganDarah} • Sisa ${p.sisaHari} hari</li>`).join("")||"<li>Tidak ada kantong mendekati kedaluwarsa.</li>"}</ul></article></div>`;
}
async function layarPendonor(){
  const d=await panggil("/api/donors");$("#konten").innerHTML=`<h1 class="judul-halaman">Data Pendonor</h1><div class="grid-dua"><article class="kartu"><div class="tabel-wrap"><table class="tabel"><thead><tr><th>ID</th><th>Nama</th><th>Golongan</th><th>Telepon</th><th>Jadwal</th></tr></thead><tbody>${d.pendonor.map(p=>`<tr><td data-label="ID">${p.id}</td><td data-label="Nama">${p.nama}</td><td data-label="Golongan">${p.golonganDarah}</td><td data-label="Telepon">${p.telepon}</td><td data-label="Jadwal">${p.tanggalJadwal||"-"}</td></tr>`).join("")}</tbody></table></div></article><article class="kartu"><h2>Tambah / jadwalkan</h2><form id="formPendonor" class="grid-form">${lapangan("nama","Nama","text","Nama Lengkap")}${lapangan("telepon","Telepon","tel","0812")}${lapangan("tanggalLahir","Tanggal lahir","date")}${lapangan("golonganDarah","Golongan darah","select","",golonganPilihan())}${lapangan("beratKg","Berat (kg)","number","45")}${lapangan("alamat","Alamat","text","Alamat")}<button class="tombol" style="grid-column:1/-1">Simpan Pendonor</button></form></article></div>`;
  $("#formPendonor").onsubmit=async e=>{e.preventDefault();const f=new FormData(e.target);const b=Object.fromEntries(f.entries());try{await panggil("/api/donors",{method:"POST",body:JSON.stringify(b)});tampilkanToast("Pendonor berhasil ditambahkan");layarPendonor()}catch(x){tampilkanToast(x.message,"gagal")}};
}
function layarSkrining(){
  $("#konten").innerHTML=`<h1 class="judul-halaman">Screening dan Donasi</h1><div class="grid-dua"><article class="kartu"><h2>Pemeriksaan</h2><form id="formSkrining" class="grid-form">${lapangan("pendonorId","ID Pendonor","text","DNR-0001")}${lapangan("beratKg","Berat (kg)","number","45")}${lapangan("hemoglobin","Hemoglobin","number","12.5")}${lapangan("sistolik","Sistolik","number","120")}${lapangan("diastolik","Diastolik","number","80")}${pilihanYaTidak("punyaPenyakitMenular","Penyakit menular")}${pilihanYaTidak("sedangSakit","Sedang sakit")}${pilihanYaTidak("hamilAtauMenyusui","Hamil atau menyusui")}<button class="tombol" style="grid-column:1/-1">Evaluasi dan Catat Donasi</button></form><div id="hasilSkrining"></div></article></div>`;
  $("#formSkrining").onsubmit=async e=>{e.preventDefault();const b=Object.fromEntries(new FormData(e.target).entries());b.punyaPenyakitMenular=b.punyaPenyakitMenular==="ya";b.sedangSakit=b.sedangSakit==="ya";b.hamilAtauMenyusui=b.hamilAtauMenyusui==="ya";try{const d=await panggil("/api/donations",{method:"POST",body:JSON.stringify(b)});$("#hasilSkrining").innerHTML=`<div class="kartu" style="margin-top:12px">${d.pesan||d.pesan}<br>ID: ${d.idSesi||"-"}</div>`;tampilkanToast(d.pesan||"Hasil skrining diperoleh")}catch(x){tampilkanToast(x.message,"gagal");$("#hasilSkrining").innerHTML=`<div class="kartu status-kritis" style="margin-top:12px">${x.message}</div>`}};
}
async function layarStok(){
  const d=await panggil("/api/stock");$("#konten").innerHTML=`<h1 class="judul-halaman">Stok Darah</h1><div class="aksi" style="margin-bottom:12px"><button id="ekspor" class="tombol">Ekspor CSV</button><button id="buang" class="tombol sekunder">Buang Kantong Kedaluwarsa</button></div><article class="kartu"><div class="tabel-wrap"><table class="tabel"><thead><tr><th>ID Kantong</th><th>Golongan</th><th>Jenis</th><th>Kedaluwarsa</th><th>Status</th></tr></thead><tbody>${d.produk.map(p=>`<tr><td data-label="ID">${p.idKantong}</td><td data-label="Golongan">${p.golonganDarah}</td><td data-label="Jenis">${p.jenisProduk}</td><td data-label="Kedaluwarsa">${p.tanggalKedaluwarsa}</td><td data-label="Status">${p.status}</td></tr>`).join("")}</tbody></table></div></article>`;
  $("#ekspor").onclick=async()=>{const r=await fetch("/api/stock/export",{headers:{Authorization:"Bearer "+token}});const blob=await r.blob();const a=document.createElement("a");a.href=URL.createObjectURL(blob);a.download="rekap-stok.csv";a.click()};
  $("#buang").onclick=async()=>{const konfirmasi=await dialogKonfirmasi("Buang seluruh kantong kedaluwarsa?");if(konfirmasi){const d=await panggil("/api/stock/discard-expired",{method:"POST",body:"{}"});tampilkanToast(d.pesan);layarStok()}};
}
async function layarPermintaan(){
  const d=await panggil("/api/requests");$("#konten").innerHTML=`<h1 class="judul-halaman">Permintaan Rumah Sakit</h1><div class="grid-dua"><article class="kartu"><h2>Ajukan Permintaan</h2><form id="formPermintaan" class="grid-form">${lapangan("idRumahSakit","ID Rumah Sakit","text","HSP-0001")}${lapangan("golonganDarah","Golongan darah","select","",golonganPilihan())}${lapangan("jenisProduk","Jenis produk","select","",'<option>PRC</option><option>FFP</option>')}${lapangan("jumlah","Jumlah","number","1")}${lapangan("prioritas","Prioritas","select","",'<option>BIASA</option><option>DARURAT</option><option>KRITIS</option>')}${lapangan("catatanKlinis","Catatan klinis","text","Kebutuhan pasien")}<button class="tombol" style="grid-column:1/-1">Ajukan Permintaan</button></form></article><article class="kartu"><h2>Antrean Prioritas</h2><div id="antrean"></div></article></div>`;
  try{const q=await panggil("/api/requests/queue");$("#antrean").innerHTML=q.antrean.map(r=>`<p><b>${r.prioritas}</b> • ${r.idPermintaan}<br>${r.golonganDarah} ${r.jenisProduk} • ${r.jumlah-r.jumlahTerpenuhi} tersisa</p>`).join("")||"Antrean kosong"}catch(e){$("#antrean").textContent=e.message}
  $("#formPermintaan").onsubmit=async e=>{e.preventDefault();const b=Object.fromEntries(new FormData(e.target).entries());b.jumlah=Number(b.jumlah);try{await panggil("/api/requests",{method:"POST",body:JSON.stringify(b)});tampilkanToast("Permintaan masuk antrean");layarPermintaan()}catch(x){tampilkanToast(x.message,"gagal")}};
}
async function layarDistribusi(){
  let d={antrean:[]};try{d=await panggil("/api/requests/queue")}catch(e){}
  const atas=d.antrean?.[0];$("#konten").innerHTML=`<h1 class="judul-halaman">Distribusi</h1><article class="kartu"><h2>Permintaan Teratas</h2>${atas?`<p><b>${atas.idPermintaan}</b> • ${atas.rumahSakit}<br>${atas.golonganDarah} ${atas.jenisProduk} • Jumlah ${atas.jumlah}</p>`:"<p>Tidak ada permintaan dalam antrean.</p>"}<button id="proses" class="tombol" ${atas?"":"disabled"}>Proses Permintaan</button><div id="ringkas"></div></article>`;
  $("#proses").onclick=async()=>{try{const r=await panggil("/api/distribution/process",{method:"POST",body:"{}"});$("#ringkas").innerHTML=`<p class="status-aman">Diproses: ${r.status}, terpenuhi ${r.jumlahTerpenuhi}/${r.jumlah}</p>`;tampilkanToast("Permintaan diproses");layarDistribusi()}catch(e){tampilkanToast(e.message,"gagal")}};
}
async function layarRiwayat(){
  const d=await panggil("/api/history");$("#konten").innerHTML=`<h1 class="judul-halaman">Riwayat/Laporan</h1><article class="kartu"><ul class="peringatan-daftar">${d.riwayat.map(r=>`<li>${typeof r==="string"?r:`${r.idSesi||""} • ${r.tanggalSesi||""} • ${r.pendonor||""}`}</li>`).join("")||"<li>Belum ada riwayat.</li>"}</ul></article>`;
}
function lapangan(nama,label,tipe="",placeholder="",pilihan=""){return pilihan?`<div class="lapangan"><label for="${nama}">${label}</label><select id="${nama}" name="${nama}">${pilihan}</select></div>`:`<div class="lapangan"><label for="${nama}">${label}</label><input id="${nama}" name="${nama}" type="${tipe}" placeholder="${placeholder}" required></div>`}
function golonganPilihan(){return ["O_POSITIF","O_NEGATIF","A_POSITIF","A_NEGATIF","B_POSITIF","B_NEGATIF","AB_POSITIF","AB_NEGATIF"].map(g=>`<option>${g}</option>`).join("")}
function pilihanYaTidak(nama,label){return `<div class="lapangan"><label for="${nama}">${label}</label><select id="${nama}" name="${nama}"><option value="tidak">Tidak</option><option value="ya">Ya</option></select></div>`}
function tampilkanToast(pesan,jenis="sukses"){const t=$("#toast");if(!t)return;t.textContent=pesan;t.className="toast tampil "+(jenis==="gagal"?"status-kritis":"status-aman");setTimeout(()=>t.className="toast",3000)}
function dialogKonfirmasi(pesan){return new Promise(selesai=>{const latar=document.createElement("div");latar.className="modal-backdrop";latar.innerHTML=`<div class="modal" role="dialog" aria-modal="true"><h2>Konfirmasi</h2><p>${pesan}</p><div class="aksi"><button id="ya" class="tombol">Ya</button><button id="tidak" class="tombol sekunder">Batal</button></div></div>`;document.body.append(latar);$("#ya",latar).onclick=()=>{latar.remove();selesai(true)};$("#tidak",latar).onclick=()=>{latar.remove();selesai(false)}})}

token=sessionStorage.getItem(tokenKey);
if(!token)tampilanMasuk();else{fetch("/api/dashboard",{headers:{Authorization:"Bearer "+token}}).then(r=>{if(r.ok){peran=peran||"ADMIN";mulaiAplikasi()}else tampilanMasuk()}).catch(()=>tampilanMasuk())}
