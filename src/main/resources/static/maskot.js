(() => {
  const pose = {
    "maskot-depan": {
      file: "maskot-depan.png.png",
      alt: "Maskot DonorIn menghadap ke depan"
    },
    "maskot-sapa": {
      file: "maskot-sapa.png.png",
      alt: "Maskot DonorIn menyapa dengan ramah"
    },
    "maskot-senang": {
      file: "maskot-senang.png.png",
      alt: "Maskot DonorIn tampak senang"
    },
    "maskot-penasaran": {
      file: "maskot-penasaran.png.png",
      alt: "Maskot DonorIn tampak penasaran"
    },
    "maskot-tunjuk": {
      file: "maskot-tunjuk.png.png",
      alt: "Maskot DonorIn menunjuk petunjuk"
    },
    "maskot-klik": {
      file: "maskot-klik.png.png",
      alt: "Maskot DonorIn bereaksi saat diklik"
    },
    "maskot-peduli": {
      file: "maskot-peduli.png.png",
      alt: "Maskot DonorIn menunjukkan kepedulian"
    },
    "maskot-serong": {
      file: "maskot-samping depan.png.png",
      alt: "Maskot DonorIn melihat dari arah serong",
      fallback: "maskot-depan"
    },
    "maskot-samping": {
      file: "maskot-samping.png.png",
      alt: "Maskot DonorIn terlihat dari samping",
      fallback: "maskot-depan"
    }
  };
  const aset = new Map();
  const asetGagal = new Set();
  const statusWadah = new WeakMap();
  let tatapanAktif = null;

  function peringatkanGambar(file, error) {
    if (asetGagal.has(file)) return;
    asetGagal.add(file);
    console.warn(`Gambar maskot gagal dimuat: ${file}`, error);
  }

  async function cariAset(namaPose) {
    const dataPose = pose[namaPose];
    if (!dataPose) return null;
    if (!aset.has(namaPose)) {
      aset.set(namaPose, (async () => {
        try {
          const jalur = `/img/maskot/${encodeURIComponent(dataPose.file)}`;
          const respons = await fetch(jalur, { cache: "force-cache" });
          if (!respons.ok) throw new Error(`HTTP ${respons.status}`);
          const tipe = respons.headers.get("Content-Type") || "";
          if (!tipe.startsWith("image/")) throw new Error(`Content-Type tidak valid: ${tipe}`);
          const blob = await respons.blob();
          if (!blob.type.startsWith("image/")) throw new Error(`Data gambar tidak valid: ${blob.type}`);
          return URL.createObjectURL(blob);
        } catch (error) {
          peringatkanGambar(dataPose.file, error);
          return null;
        }
      })());
    }
    const url = await aset.get(namaPose);
    if (url || !dataPose.fallback) return url;
    return cariAset(dataPose.fallback);
  }

  function bisaMenoleh() {
    return window.innerWidth > 900 && !window.matchMedia("(pointer: coarse)").matches;
  }

  function hentikanTatapan() {
    if (!tatapanAktif) return;
    clearTimeout(tatapanAktif.idle);
    window.removeEventListener("mousemove", tatapanAktif.gerak);
    window.removeEventListener("mouseout", tatapanAktif.pointerKeluar);
    window.removeEventListener("blur", tatapanAktif.keluar);
    tatapanAktif = null;
  }

  function siapkanTatapan(wadah, namaPose, opsi, status) {
    if (!opsi.login || opsi.reaksi) return;
    if (tatapanAktif?.wadah === wadah) return;
    hentikanTatapan();

    const opsiAwal = { ...opsi, terbalik: false };
    const tatapan = { wadah, idle: null, terakhir: 0, poseKini: namaPose, terbalik: false };
    const tunjukkanPose = (poseBaru, terbalik = false) => {
      if (tatapan.poseKini === poseBaru && tatapan.terbalik === terbalik) return;
      tatapan.poseKini = poseBaru;
      tatapan.terbalik = terbalik;
      tampilMaskot(wadah, poseBaru, { ...opsiAwal, terbalik });
    };
    const pulihkan = () => {
      clearTimeout(tatapan.idle);
      tatapan.idle = null;
      if (!wadah.isConnected) {
        hentikanTatapan();
      } else if (!status.pemulihan) {
        tunjukkanPose(namaPose);
      } else {
        tatapan.idle = setTimeout(pulihkan, 100);
      }
    };
    tatapan.gerak = event => {
      if (!wadah.isConnected) {
        hentikanTatapan();
        return;
      }
      if (!bisaMenoleh()) {
        pulihkan();
        return;
      }
      const sekarang = Date.now();
      if (sekarang - tatapan.terakhir < 100) return;
      tatapan.terakhir = sekarang;
      if (status.pemulihan) return;

      clearTimeout(tatapan.idle);
      const batas = wadah.getBoundingClientRect();
      const tengah = batas.left + batas.width / 2;
      if (Math.abs(event.clientX - tengah) < 8) {
        tunjukkanPose(namaPose);
      } else {
        tunjukkanPose("maskot-serong", event.clientX < tengah);
      }
      tatapan.idle = setTimeout(pulihkan, 2000);
    };
    tatapan.keluar = pulihkan;
    tatapan.pointerKeluar = event => {
      if (event.relatedTarget === null) pulihkan();
    };
    tatapanAktif = tatapan;
    window.addEventListener("mousemove", tatapan.gerak);
    window.addEventListener("mouseout", tatapan.pointerKeluar);
    window.addEventListener("blur", tatapan.keluar);
  }

  function tampilMaskot(container, namaPose, opsi = {}) {
    const wadah = typeof container === "string"
      ? document.querySelector(container)
      : container;
    if (!(wadah instanceof Element) || !pose[namaPose]) return;

    let status = statusWadah.get(wadah);
    if (!status) {
      status = { generasi: 0, pemulihan: null };
      statusWadah.set(wadah, status);
    }
    clearTimeout(status.pemulihan);
    status.pemulihan = null;
    const generasi = ++status.generasi;
    const ukuranNama = ["sm", "md", "lg"].includes(opsi.ukuran) ? opsi.ukuran : "md";
    const ukuran = {sm: 64, md: 96, lg: 128}[ukuranNama];
    const interaktif = opsi.interaktif !== false && namaPose !== "maskot-klik";

    wadah.replaceChildren();
    wadah.classList.add("maskot-slot");
    for (const nama of ["sm", "md", "lg"]) {
      wadah.classList.toggle(`maskot-ukuran-${nama}`, nama === ukuranNama);
    }
    wadah.classList.toggle("maskot-login", Boolean(opsi.login));
    wadah.classList.toggle("maskot-toast", Boolean(opsi.toast));
    wadah.classList.toggle("maskot-loading", Boolean(opsi.loading));
    wadah.classList.toggle("maskot-statis", Boolean(opsi.statis));
    wadah.classList.toggle("maskot-reaksi", Boolean(opsi.reaksi));
    wadah.hidden = true;

    void cariAset(namaPose).then(url => {
      if (!url || generasi !== status.generasi || !wadah.isConnected) return;
      const gambar = document.createElement("img");
      gambar.className = "maskot-gambar";
      gambar.classList.toggle("maskot-terbalik", Boolean(opsi.terbalik));
      gambar.src = url;
      gambar.alt = opsi.alt || pose[namaPose].alt;
      gambar.width = ukuran;
      gambar.height = ukuran;
      gambar.draggable = false;
      if (interaktif) {
        gambar.tabIndex = 0;
        gambar.setAttribute("role", "button");
        gambar.setAttribute("aria-label", `${gambar.alt}; klik untuk melihat reaksi`);
        const bereaksi = () => {
          if (status.generasi !== generasi || status.pemulihan) return;
          tampilMaskot(wadah, "maskot-klik", {
            ...opsi,
            interaktif: false,
            reaksi: true
          });
          const generasiReaksi = status.generasi;
          status.pemulihan = setTimeout(() => {
            if (status.generasi !== generasiReaksi) return;
            status.pemulihan = null;
            tampilMaskot(wadah, namaPose, opsi);
          }, 850);
        };
        gambar.addEventListener("click", bereaksi);
        gambar.addEventListener("keydown", event => {
          if (event.key === "Enter" || event.key === " ") {
            event.preventDefault();
            bereaksi();
          }
        });
      }
      gambar.addEventListener("load", () => {
        if (generasi === status.generasi && wadah.isConnected) wadah.hidden = false;
      }, { once: true });
      gambar.addEventListener("error", () => {
        if (generasi !== status.generasi) return;
        peringatkanGambar(pose[namaPose].file, new Error("Gambar tidak dapat didekode"));
        wadah.replaceChildren();
        wadah.hidden = true;
      }, { once: true });
      wadah.append(gambar);
    });

    siapkanTatapan(wadah, namaPose, opsi, status);
  }

  window.tampilMaskot = tampilMaskot;
})();
