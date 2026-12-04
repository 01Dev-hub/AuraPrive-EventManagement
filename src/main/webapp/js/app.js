/**
 * AURA PRIVÉ — Royal Sovereign Vault Trivia & Offline Experience
 * Features a Royal Burgundy, Imperial Emerald & 24K Gold aesthetic,
 * multiple Cut/Close (✕) controls, and an 8-question Grand Verdict summary.
 */
(function () {
  const TRIVIA_BANK = [
    {
      category: "HOSPITALITY BILLIONAIRES",
      question:
        "Who founded Shangri-La Hotels and Resorts in Singapore (1971) and topped Forbes' 2026 Malaysia rich list with over $12 billion?",
      options: [
        "Robert Kuok",
        "Vikas Oberoi",
        "J.W. Marriott Jr.",
        "Kwek Leng Beng",
      ],
      answer: 0,
      fact: "Robert Kuok opened the first Shangri-La hotel in Singapore in 1971 and remained Malaysia's richest billionaire on Forbes' 2026 list.",
    },
    {
      category: "GUINNESS WORLD RECORDS",
      question:
        "Which hotel suite holds the Guinness World Record (certified April 2025) as the world's most expensive published room at $114,767 per night?",
      options: [
        "Royal Mansion, Atlantis The Royal",
        "The Mark Penthouse, New York",
        "Royal Penthouse Suite, Geneva",
        "Empathy Suite, Las Vegas",
      ],
      answer: 1,
      fact: "The 10,000 sq. ft. duplex Penthouse at The Mark Hotel in Manhattan was certified by Guinness at $114,767/night including taxes and breakfast.",
    },
    {
      category: "RECORD PRIVATE EVENTS",
      question:
        "Whose 2004 celebration in France holds the Guinness World Record title for the most expensive wedding at $55 million?",
      options: [
        "Prince William & Kate Middleton",
        "Jeff Bezos & Lauren Sánchez",
        "Vanisha Mittal & Amit Bhatia",
        "Priya Sachdev & Vikram Chatwal",
      ],
      answer: 2,
      fact: "Vanisha Mittal and Amit Bhatia's 2004 French palace wedding holds the certified Guinness World Record title at $55 million.",
    },
    {
      category: "ULTRA-LUXURY GALAS",
      question:
        "Which 2016 Moscow wedding at Safisa banqueting venue, featuring performances by Jennifer Lopez and Sting, carried an estimated $1 billion cost?",
      options: [
        "Said Gutseriev & Khadija Uzhakhova",
        "Isha Ambani & Anand Piramal",
        "Petra Ecclestone & James Stunt",
        "Angelababy & Huang Xiaoming",
      ],
      answer: 0,
      fact: "Held on March 26, 2016 at Safisa in Moscow, the Gutseriev-Uzhakhova wedding had a press-estimated cost of $1 billion.",
    },
    {
      category: "BOOKING ANALYTICS",
      question:
        "Which four-month window represents the peak luxury destination wedding and palace buyout season across Udaipur, Jaipur, and Jodhpur?",
      options: [
        "May to August",
        "July to October",
        "November to February",
        "March to June",
      ],
      answer: 2,
      fact: "November through February is peak luxury event season across Rajasthan's heritage palaces due to mild winter weather and auspicious dates.",
    },
    {
      category: "SANCTUARY 01 // UDAIPUR",
      question:
        "What was the original royal name of Udaipur's Taj Lake Palace when Maharana Jagat Singh II completed it on Lake Pichola in 1746?",
      options: ["Jag Mandir", "Jag Niwas", "Rambagh", "Sajjan Garh"],
      answer: 1,
      fact: "Completed in 1746 on a 4-acre island in Lake Pichola as Jag Niwas, it became India's first palace converted into a luxury hotel in 1963.",
    },
    {
      category: "SANCTUARY 02 // JODHPUR",
      question:
        "How many rooms does Jodhpur's Umaid Bhawan Palace contain, making it one of the world's largest private residences?",
      options: ["185 rooms", "240 rooms", "347 rooms", "420 rooms"],
      answer: 2,
      fact: "Umaid Bhawan Palace in Jodhpur houses 347 rooms and still serves as the principal residence of the erstwhile Jodhpur royal family.",
    },
    {
      category: "HERITAGE CINEMA LORE",
      question:
        "Which 1983 James Bond film featured Udaipur's Taj Lake Palace on screen as the floating residence of its titular character?",
      options: ["Octopussy", "Skyfall", "Casino Royale", "Tomorrow Never Dies"],
      answer: 0,
      fact: "Udaipur's Taj Lake Palace, Jag Mandir, and Monsoon Palace were major filming locations for the 1983 James Bond film Octopussy.",
    },
  ];

  const ROMAN = ["I", "II", "III", "IV"];
  let shuffled = [];
  let currentIndex = 0;
  let score = 0;
  let correctCount = 0;
  let streak = 0;
  let answered = false;

  function shuffleQuestions() {
    shuffled = TRIVIA_BANK.slice().sort(() => Math.random() - 0.5);
    currentIndex = 0;
    score = 0;
    correctCount = 0;
    streak = 0;
  }

  function closeQuizModal() {
    const modal = document.getElementById("apOfflineQuizModal");
    if (modal) modal.style.display = "none";
  }

  function injectQuizUi() {
    if (document.getElementById("apOfflineQuizModal")) return;

    // Floating Royal Pill Launcher (with its own ✕ dismiss button)
    if (!sessionStorage.getItem("apHideTriviaPill")) {
      const pillWrap = document.createElement("div");
      pillWrap.id = "apQuizTriggerWrap";
      Object.assign(pillWrap.style, {
        position: "fixed",
        bottom: "22px",
        right: "22px",
        zIndex: "9998",
        display: "inline-flex",
        alignItems: "center",
        background: "linear-gradient(135deg, #24111a 0%, #140f0c 100%)",
        border: "1.5px solid #d4af37",
        borderRadius: "999px",
        boxShadow:
          "0 10px 28px rgba(0,0,0,0.75), 0 0 14px rgba(212,175,55,0.22)",
        overflow: "hidden",
      });

      const openBtn = document.createElement("button");
      openBtn.type = "button";
      openBtn.innerHTML = "&#9670; ROYAL VAULT TRIVIA";
      openBtn.title = "Open Royal Hospitality & Record Events Quiz";
      Object.assign(openBtn.style, {
        background: "transparent",
        color: "#f2d675",
        border: "none",
        padding: "11px 16px 11px 18px",
        fontSize: "11.5px",
        fontWeight: "700",
        letterSpacing: "1.6px",
        cursor: "pointer",
      });
      openBtn.addEventListener("click", () => openQuizModal(false));

      const hidePillBtn = document.createElement("button");
      hidePillBtn.type = "button";
      hidePillBtn.innerHTML = "&times;";
      hidePillBtn.title = "Hide Trivia Launcher";
      Object.assign(hidePillBtn.style, {
        background: "rgba(212, 175, 55, 0.12)",
        color: "#d4af37",
        border: "none",
        borderLeft: "1px solid rgba(212, 175, 55, 0.3)",
        padding: "10px 13px",
        fontSize: "15px",
        fontWeight: "700",
        cursor: "pointer",
        lineHeight: "1",
      });
      hidePillBtn.addEventListener("click", () => {
        sessionStorage.setItem("apHideTriviaPill", "1");
        pillWrap.remove();
      });

      pillWrap.appendChild(openBtn);
      pillWrap.appendChild(hidePillBtn);
      document.body.appendChild(pillWrap);
    }

    // Grand Royal Modal Backdrop
    const modal = document.createElement("div");
    modal.id = "apOfflineQuizModal";
    Object.assign(modal.style, {
      display: "none",
      position: "fixed",
      inset: "0",
      zIndex: "10000",
      background: "rgba(7, 4, 6, 0.92)",
      backdropFilter: "blur(10px)",
      alignItems: "center",
      justifyContent: "center",
      padding: "20px",
    });

    // Clicking outside the royal card closes the modal
    modal.addEventListener("click", (e) => {
      if (e.target === modal) closeQuizModal();
    });

    modal.innerHTML = `
            <div style="
                background: radial-gradient(circle at top left, #2b111d 0%, #150f0c 48%, #0d1a16 100%);
                border: 2px solid #d4af37;
                outline: 1px solid rgba(212, 175, 55, 0.35);
                outline-offset: -7px;
                border-radius: 18px;
                max-width: 720px;
                width: 96%;
                padding: 36px 40px;
                color: #faf3e3;
                font-family: Inter, sans-serif;
                box-shadow: 0 32px 90px rgba(0, 0, 0, 0.92), 0 0 40px rgba(212, 175, 55, 0.16);
                position: relative;
            ">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;margin-bottom:16px;">
                    <div>
                        <div style="font-size:10px;letter-spacing:3.2px;color:#d4af37;font-weight:700;">&#10022; AURA PRIVÉ &bull; IMPERIAL ARCHIVE &#10022;</div>
                        <div id="apQuizStatusBadge" style="font-size:11.5px;letter-spacing:1.8px;color:#f2d675;margin-top:4px;font-weight:600;">SOVEREIGN HOSPITALITY &amp; RECORD EVENTS TRIVIA</div>
                    </div>
                    <button id="apQuizCloseTop" type="button" title="Close Quiz (Esc)" style="
                        width: 40px;
                        height: 40px;
                        border-radius: 50%;
                        background: rgba(138, 44, 44, 0.25);
                        border: 1.5px solid #d4af37;
                        color: #faf3e3;
                        font-size: 20px;
                        font-weight: 600;
                        cursor: pointer;
                        display: inline-flex;
                        align-items: center;
                        justify-content: center;
                        flex-shrink: 0;
                    ">&times;</button>
                </div>

                <div id="apQuizPlayBody">
                    <div style="
                        display:flex;
                        justify-content:space-between;
                        align-items:center;
                        flex-wrap:wrap;
                        gap:10px;
                        background: rgba(10, 8, 7, 0.72);
                        border: 1px solid rgba(212, 175, 55, 0.35);
                        border-radius: 10px;
                        padding: 12px 18px;
                        margin-bottom: 22px;
                        font-size: 13px;
                    ">
                        <span id="apQuizCategory" style="color:#e5c158;letter-spacing:1.5px;font-weight:700;"></span>
                        <span style="color:#dfd3bc;">
                            Score: <strong id="apQuizScore" style="color:#7ef2a9;font-size:15px;">0</strong>
                            &nbsp;&bull;&nbsp;
                            Streak: <strong id="apQuizStreak" style="color:#f2d675;font-size:15px;">0</strong>
                        </span>
                    </div>

                    <h2 id="apQuizQuestion" style="
                        font-family: Georgia, serif;
                        font-weight: 400;
                        font-size: 23px;
                        line-height: 1.48;
                        margin: 0 0 22px;
                        color: #fff9ed;
                    "></h2>

                    <div id="apQuizOptions" style="display:flex;flex-direction:column;gap:12px;"></div>

                    <div id="apQuizFact" style="
                        display:none;
                        margin-top: 18px;
                        padding: 14px 18px;
                        border-radius: 10px;
                        background: linear-gradient(135deg, rgba(16, 56, 38, 0.85), rgba(11, 32, 23, 0.9));
                        border: 1px solid #39995b;
                        color: #d6f7e1;
                        font-size: 13.5px;
                        line-height: 1.65;
                    "></div>

                    <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;margin-top:24px;padding-top:16px;border-top:1px solid rgba(212,175,55,0.2);">
                        <div style="display:flex;align-items:center;gap:14px;">
                            <span id="apQuizProgress" style="font-size:12px;color:#cbbba0;letter-spacing:0.8px;"></span>
                            <button id="apQuizExitText" type="button" style="background:transparent;border:1px solid #6e3535;color:#f09c9c;border-radius:6px;padding:7px 12px;font-size:11px;letter-spacing:1px;cursor:pointer;">&times; EXIT QUIZ</button>
                        </div>
                        <button id="apQuizNext" type="button" style="
                            display:none;
                            background: linear-gradient(135deg, #ebd07a 0%, #c89d28 100%);
                            color: #0b0907;
                            border: none;
                            border-radius: 8px;
                            padding: 12px 24px;
                            font-weight: 800;
                            font-size: 12px;
                            letter-spacing: 1.6px;
                            cursor: pointer;
                            box-shadow: 0 6px 20px rgba(212, 175, 55, 0.35);
                        ">NEXT QUESTION &rarr;</button>
                    </div>
                </div>

                <div id="apQuizSummaryBody" style="display:none;text-align:center;padding:18px 8px;">
                    <div style="font-size:11px;letter-spacing:3px;color:#d4af37;margin-bottom:8px;">ALL 8 ARCHIVE RECORDS COMPLETED</div>
                    <h2 id="apQuizRankTitle" style="font-family:Georgia,serif;font-weight:400;font-size:30px;color:#fff9ed;margin:0 0 14px;"></h2>
                    <div id="apQuizFinalStats" style="
                        background: rgba(10, 8, 7, 0.78);
                        border: 1px solid rgba(212, 175, 55, 0.4);
                        border-radius: 12px;
                        padding: 20px;
                        margin: 0 auto 24px;
                        max-width: 440px;
                        font-size: 15px;
                        line-height: 1.9;
                        color: #eadec9;
                    "></div>
                    <div style="display:flex;justify-content:center;gap:14px;flex-wrap:wrap;">
                        <button id="apQuizRestart" type="button" style="
                            background: linear-gradient(135deg, #ebd07a 0%, #c89d28 100%);
                            color: #0b0907;
                            border: none;
                            border-radius: 8px;
                            padding: 13px 24px;
                            font-weight: 800;
                            font-size: 12px;
                            letter-spacing: 1.5px;
                            cursor: pointer;
                        ">PLAY NEW SHUFFLED ROUND</button>
                        <button id="apQuizFinishClose" type="button" style="
                            background: rgba(138, 44, 44, 0.3);
                            color: #faf3e3;
                            border: 1.5px solid #d4af37;
                            border-radius: 8px;
                            padding: 13px 24px;
                            font-weight: 700;
                            font-size: 12px;
                            letter-spacing: 1.5px;
                            cursor: pointer;
                        ">&times; RETURN TO PORTAL</button>
                    </div>
                </div>
            </div>
        `;
    document.body.appendChild(modal);

    document
      .getElementById("apQuizCloseTop")
      .addEventListener("click", closeQuizModal);
    document
      .getElementById("apQuizExitText")
      .addEventListener("click", closeQuizModal);
    document
      .getElementById("apQuizFinishClose")
      .addEventListener("click", closeQuizModal);

    document.getElementById("apQuizRestart").addEventListener("click", () => {
      shuffleQuestions();
      document.getElementById("apQuizSummaryBody").style.display = "none";
      document.getElementById("apQuizPlayBody").style.display = "block";
      renderQuestion();
    });

    document.getElementById("apQuizNext").addEventListener("click", () => {
      currentIndex++;
      if (currentIndex >= shuffled.length) {
        showCompletionSummary();
      } else {
        renderQuestion();
      }
    });

    document.addEventListener("keydown", (e) => {
      if (e.key === "Escape") closeQuizModal();
    });
  }

  function showCompletionSummary() {
    document.getElementById("apQuizPlayBody").style.display = "none";
    document.getElementById("apQuizSummaryBody").style.display = "block";

    const maxScore = shuffled.length * 10;
    let rank = "Initiated Sanctuary Guest";
    if (correctCount >= 7) rank = "Grand Sovereign Connoisseur";
    else if (correctCount >= 5) rank = "Imperial Palace Insider";
    else if (correctCount >= 3) rank = "Diplomatic Circle Patron";

    document.getElementById("apQuizRankTitle").innerText = rank;
    document.getElementById("apQuizFinalStats").innerHTML =
      "<div>Final Score: <strong style='color:#7ef2a9;font-size:19px;'>" +
      score +
      " / " +
      maxScore +
      " PTS</strong></div>" +
      "<div>Verified Answers: <strong style='color:#f2d675;'>" +
      correctCount +
      " of " +
      shuffled.length +
      "</strong></div>";
  }

  function openQuizModal(isOfflineEvent) {
    injectQuizUi();
    if (shuffled.length === 0 || currentIndex >= shuffled.length) {
      shuffleQuestions();
    }
    document.getElementById("apQuizSummaryBody").style.display = "none";
    document.getElementById("apQuizPlayBody").style.display = "block";

    const badge = document.getElementById("apQuizStatusBadge");
    badge.innerText = isOfflineEvent
      ? "INTERNET OFFLINE — LOCAL SOVEREIGN VAULT TRIVIA ACTIVE"
      : "SOVEREIGN HOSPITALITY & RECORD EVENTS TRIVIA";
    badge.style.color = isOfflineEvent ? "#ff9c9c" : "#f2d675";

    document.getElementById("apOfflineQuizModal").style.display = "flex";
    renderQuestion();
  }

  function renderQuestion() {
    answered = false;
    const item = shuffled[currentIndex];
    document.getElementById("apQuizCategory").innerText = item.category;
    document.getElementById("apQuizQuestion").innerText = item.question;
    document.getElementById("apQuizScore").innerText = score;
    document.getElementById("apQuizStreak").innerText = streak;
    document.getElementById("apQuizProgress").innerText =
      "Question " + (currentIndex + 1) + " of " + shuffled.length;

    const factBox = document.getElementById("apQuizFact");
    factBox.style.display = "none";
    factBox.innerText = "";

    const nextBtn = document.getElementById("apQuizNext");
    nextBtn.style.display = "none";
    nextBtn.innerHTML =
      currentIndex === shuffled.length - 1
        ? "VIEW ROYAL VERDICT &rarr;"
        : "NEXT QUESTION &rarr;";

    const optionsDiv = document.getElementById("apQuizOptions");
    optionsDiv.innerHTML = "";

    item.options.forEach((optText, idx) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.innerHTML =
        "<span style='color:#d4af37;font-family:Georgia,serif;font-weight:700;margin-right:12px;'>" +
        ROMAN[idx] +
        ".</span>" +
        optText;
      Object.assign(btn.style, {
        textAlign: "left",
        background: "rgba(18, 12, 14, 0.9)",
        color: "#faf3e3",
        border: "1px solid rgba(212, 175, 55, 0.35)",
        borderRadius: "10px",
        padding: "14px 18px",
        fontSize: "15px",
        cursor: "pointer",
        transition: "all 0.16s ease",
      });
      btn.addEventListener("mouseenter", () => {
        if (!answered) btn.style.borderColor = "#d4af37";
      });
      btn.addEventListener("mouseleave", () => {
        if (!answered) btn.style.borderColor = "rgba(212, 175, 55, 0.35)";
      });
      btn.addEventListener("click", () => handleAnswer(idx));
      optionsDiv.appendChild(btn);
    });
  }

  function handleAnswer(selectedIdx) {
    if (answered) return;
    answered = true;

    const item = shuffled[currentIndex];
    const allBtns = document
      .getElementById("apQuizOptions")
      .querySelectorAll("button");

    allBtns.forEach((b, idx) => {
      b.style.cursor = "default";
      if (idx === item.answer) {
        b.style.background = "linear-gradient(135deg, #123b28, #0c261a)";
        b.style.borderColor = "#47b872";
        b.style.color = "#9cf7bd";
      } else if (idx === selectedIdx) {
        b.style.background = "linear-gradient(135deg, #3d1219, #260b10)";
        b.style.borderColor = "#c94a5a";
        b.style.color = "#ffb0b8";
      }
    });

    if (selectedIdx === item.answer) {
      score += 10;
      correctCount += 1;
      streak += 1;
    } else {
      streak = 0;
    }

    document.getElementById("apQuizScore").innerText = score;
    document.getElementById("apQuizStreak").innerText = streak;

    const factBox = document.getElementById("apQuizFact");
    factBox.innerHTML = "<strong>Verified Record:</strong> " + item.fact;
    factBox.style.display = "block";

    const nextBtn = document.getElementById("apQuizNext");
    nextBtn.style.display = "inline-block";
  }

  function triggerOfflineOnce() {
    if (!sessionStorage.getItem("apOfflinePrompted")) {
      sessionStorage.setItem("apOfflinePrompted", "1");
      openQuizModal(true);
    }
  }

  function checkRealInternet() {
    if (!navigator.onLine) {
      triggerOfflineOnce();
      return;
    }
    fetch("https://api.qrserver.com/favicon.ico", {
      mode: "no-cors",
      cache: "no-store",
    })
      .then(() => {
        sessionStorage.removeItem("apOfflinePrompted");
      })
      .catch(() => {
        triggerOfflineOnce();
      });
  }

  window.AuraPriveQuiz = { open: openQuizModal };

  document.addEventListener("DOMContentLoaded", () => {
    injectQuizUi();
    checkRealInternet();
  });

  window.addEventListener("offline", () => {
    sessionStorage.setItem("apOfflinePrompted", "1");
    openQuizModal(true);
  });

  window.addEventListener("online", () => {
    sessionStorage.removeItem("apOfflinePrompted");
    const badge = document.getElementById("apQuizStatusBadge");
    if (badge) {
      badge.innerText = "CONNECTION RESTORED — LIVE SANCTUARY SYNC READY";
      badge.style.color = "#7ef2a9";
    }
  });
})();
