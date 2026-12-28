// Doku Focus | Paste into Extensions > Apps Script of the private Doku Focus template or a blank private sheet.
// Run setup once in the editor. Deploy as owner, anonymous read/write API.
// Only active texts are public. Anonymous counts are estimates, never billing evidence.
const DF_KEY = 'DOKU_FOCUS_SHEET_V1';
const DF_ID = /^[A-Za-z][A-Za-z0-9_-]{0,63}$/;
const DF_MAX = 200;

function setup() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  if (!ss) throw Error('Open Apps Script from a new Google Sheet.');
  const props = PropertiesService.getScriptProperties();
  const id = props.getProperty(DF_KEY);
  if (id && id !== ss.getId()) throw Error('This project is already bound.');
  let a = ss.getSheetByName('Ads'), log = ss.getSheetByName('Events');
  const prepared = Boolean(a || log);
  if (prepared) {
    if (!a || !log ||
        a.getRange('B4:E4').getDisplayValues()[0].join('|') !== 'Ad ID|Public text|Active|Reported impressions' ||
        log.getRange('B4:E4').getDisplayValues()[0].join('|') !== 'Received (Tehran)|Event ID|Ad ID|Impressions')
      throw Error('Unexpected template. Existing data left unchanged.');
    if (id) return;
    if (a.getMaxRows()<204) a.insertRowsAfter(a.getMaxRows(),204-a.getMaxRows());
    if (log.getMaxRows()<1000) log.insertRowsAfter(log.getMaxRows(),1000-log.getMaxRows());
  } else {
    const initial = ss.getSheets()[0];
    if (id || ss.getSheets().length !== 1 || initial.getLastRow())
      throw Error('Use the Doku Focus template or a blank sheet.');
    a = initial.setName('Ads');
    log = ss.insertSheet('Events');
  }
  ss.setSpreadsheetLocale('en_US');
  ss.setSpreadsheetTimeZone('Asia/Tehran');
  function layout(s,title,headers,widths) {
    s.setFrozenRows(4).setHiddenGridlines(true).setColumnWidth(1,18);
    s.getRange('B2').setValue(title).setFontSize(14).setFontWeight('bold');
    s.getRange('B3').setValue(s.getName()).setFontColor('#685728');
    s.getRange(4,2,1,headers.length).setValues([headers])
      .setFontWeight('bold').setBackground('#F7CB4B').setFontColor('#26231A');
    widths.forEach((w,i)=>s.setColumnWidth(i+2,w));
  }
  if (prepared) {
    a.setFrozenRows(4);
    log.setFrozenRows(4);
    a.getRange('D5:D204').setDataValidation(SpreadsheetApp.newDataValidation().requireCheckbox().build());
  } else {
    layout(a,'Doku Focus · Campaigns',['Ad ID','Public text','Active','Reported impressions'],[220,540,95,190]);
    layout(log,'Doku Focus · Received reports',['Received (Tehran)','Event ID','Ad ID','Impressions'],[220,340,220,130]);
    a.getRange('B5:C204').setNumberFormat('@').setFontColor('#174A9B');
    a.getRange('C5:C204').setWrap(true);
    a.getRange('D5:D204').insertCheckboxes();
    a.getRange('B5:D5').setValues([['story-ad','جای گوش دادن به داستان بقیه برو تو https://dokubook.ir داستان خودت رو بنویس =)',true]]);
    a.setRowHeight(5,48);
  }
  a.getRange('E5:E204').setFormulas(Array.from({length:DF_MAX},(_,i)=>
    ['=IF(B'+(i+5)+'="","",SUMIF(Events!D$5:D,B'+(i+5)+',Events!E$5:E))']));
  log.getRange('B5:B').setNumberFormat('yyyy-mm-dd hh:mm:ss');
  log.getRange('C5:D').setNumberFormat('@');
  a.getRange('B4').setNote('Use a unique permanent ID starting with a letter. Uncheck Active to retire a campaign.');
  a.getRange('C4').setNote('Public when active. One line, 1–400 characters. No HTML.');
  a.getRange('E4').setNote('All-time counts reported to this endpoint. Anonymous and unverified.');
  SpreadsheetApp.flush();
  props.setProperty(DF_KEY,ss.getId());
}

function book_() {
  return SpreadsheetApp.openById(PropertiesService.getScriptProperties().getProperty(DF_KEY));
}
function catalog_(ss) {
  const rows=ss.getSheetByName('Ads').getRange(5,2,DF_MAX,3).getValues();
  const seen=new Set(), folded=new Set(), ads=[];
  for(const [key,body,enabled] of rows){
    const id=String(key).trim(), text=String(body).trim();
    if(!id && !text && enabled!==true)continue;
    if(!DF_ID.test(id)||folded.has(id.toLowerCase()))throw Error('Check ad IDs');
    folded.add(id.toLowerCase());
    seen.add(id);
    if(enabled!==true)continue;
    if(!text || text.length>400 || /[\r\n<>\u0000]/.test(text))throw Error('Check ad text');
    ads.push({id,text});
  }
  return {seen,ads};
}
function json_(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj)).setMimeType(ContentService.MimeType.JSON);
}
function doGet(e) {
  try {
    const ads=catalog_(book_()).ads;
    const mode=(e && e.parameter && e.parameter.mode)||'ads';
    if(mode==='health')return json_({ok:true,version:1,active:ads.length});
    if(mode==='csv'){
      const csv=['id,text'].concat(ads.map(a=>a.id+',"'+a.text.replace(/"/g,'""')+'"')).join('\n');
      if(Utilities.newBlob(csv).getBytes().length>65536)return json_({ok:false,error:'too_large'});
      return ContentService.createTextOutput(csv).setMimeType(ContentService.MimeType.CSV);
    }
    return json_({ok:true,version:1,ads});
  }catch(_){return json_({ok:false,error:'check_setup_or_ads'});}
}
function parseReport_(raw) {
  if(typeof raw!=='string'||raw.length>512)return null;
  let p;
  try{p=JSON.parse(raw);}catch(_){return null;}
  if(!p||Object.keys(p).sort().join(',')!=='adId,count,eventId')return null;
  if(typeof p.adId!=='string'||!DF_ID.test(p.adId)||
     typeof p.eventId!=='string'||!/^evt-[a-f0-9]{32}$/.test(p.eventId)||
     !Number.isInteger(p.count)||p.count<1||p.count>100)return null;
  return p;
}
function doPost(e) {
  const raw=e && e.postData && e.postData.contents;
  // Test network connectivity without writing or creating an impression.
  if(raw==='{"probe":true}')return json_({ok:true,probe:true,stored:false});
  const p=parseReport_(raw);
  if(!p)return json_({ok:false,error:'invalid'});
  const lock=LockService.getScriptLock();
  if(!lock.tryLock(4000))return json_({ok:false,error:'retry'});
  try {
    const ss=book_(), log=ss.getSheetByName('Events');
    const end=log.getLastRow();
    if(end>=5){
      const hit=log.getRange(5,3,end-4,1).createTextFinder(p.eventId)
        .matchEntireCell(true).matchCase(true).useRegularExpression(false).findNext();
      if(hit){
        const [ad,n]=log.getRange(hit.getRow(),4,1,2).getValues()[0];
        if(ad!==p.adId||n!==p.count)return json_({ok:false,error:'conflict'});
        return json_({ok:true,eventId:p.eventId,duplicate:true});
      }
    }
    if(!catalog_(ss).seen.has(p.adId))return json_({ok:false,error:'unknown_ad'});
    if(end>=50004)return json_({ok:false,error:'capacity'});
    log.appendRow(['',new Date(),p.eventId,p.adId,p.count]);
    SpreadsheetApp.flush();
    return json_({ok:true,eventId:p.eventId,duplicate:false});
  } catch(_){return json_({ok:false,error:'retry'});}
  finally{lock.releaseLock();}
}
