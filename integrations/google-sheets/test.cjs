const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');
const rows=[], catalog=[['story-ad','سلام, "دنیا"',true],['old','private',false]];
let lock=true;
const log={getLastRow:()=>4+rows.length,appendRow:r=>rows.push(r),
 getRange:(row,col)=>({getValues:()=>[rows[row-5].slice(col-1)],
 createTextFinder:id=>({matchEntireCell(){return this},matchCase(){return this},useRegularExpression(){return this},findNext(){
 const i=rows.findIndex(r=>r[2]===id);return i<0?null:{getRow:()=>i+5}}})})};
const ss={getSheetByName:n=>n==='Ads'?{getRange:()=>({getValues:()=>catalog})}:log};
const ctx={ContentService:{MimeType:{},createTextOutput:t=>({setMimeType:()=>t})},
 Utilities:{newBlob:x=>({getBytes:()=>Buffer.from(x)})},PropertiesService:{getScriptProperties:()=>({getProperty:()=>1})},
 SpreadsheetApp:{openById:()=>ss,flush(){}},LockService:{getScriptLock:()=>({tryLock:()=>lock,releaseLock(){}})}};
vm.runInNewContext(fs.readFileSync(__dirname+'/Code.gs','utf8'),ctx);
const post=p=>JSON.parse(ctx.doPost({postData:{contents:JSON.stringify(p)}}));
const get=mode=>ctx.doGet({parameter:{mode}});
assert.equal(JSON.parse(get('health')).active,1);
assert.equal(JSON.parse(get('ads')).ads.length,1);
assert.equal(get('csv'),'id,text\nstory-ad,"سلام, ""دنیا"""');
assert.equal(post({probe:true}).stored,false);assert.equal(rows.length,0);
const p={eventId:'evt-'+'a'.repeat(32),adId:'story-ad',count:3};
assert.equal(post(p).duplicate,false);assert.equal(post(p).duplicate,true);
assert.equal(post({...p,count:4}).error,'conflict');
assert.equal(post({...p,adId:'=bad'}).error,'invalid');
assert.equal(post({...p,count:-2}).error,'invalid');
assert.equal(post({...p,device:'no'}).error,'invalid');
assert.equal(post({...p,eventId:'evt-'+'b'.repeat(32),adId:'fake'}).error,'unknown_ad');
lock=false;assert.equal(post(p).error,'retry');assert.equal(rows.length,1);
catalog[0][2]=false;assert.deepEqual(JSON.parse(get('ads')).ads,[]);
console.log('PASS: feed, CSV, probe, retry, deduplication, conflict, inactive and invalid inputs');
catalog.push(['Story-AD','other',true]);
assert.equal(JSON.parse(get('ads')).ok,false);
let bound, valid=false, writes=0;
const tab=headers=>({getMaxRows:()=>1000,setFrozenRows(){},getRange:range=>({
  getDisplayValues:()=>[headers.split('|')],setNumberFormat(){},setNote(){},setDataValidation(){},
  setFormulas(f){assert.equal(range,'E5:E204');assert.equal(f.length,200);assert.match(f[199][0],/B204/);writes++}
})});
const template={getId:()=>'sample',setSpreadsheetLocale(){},setSpreadsheetTimeZone(){},
 getSheetByName:n=>n==='Ads'?tab(valid?'Ad ID|Public text|Active|Reported impressions':'other'):tab('Received (Tehran)|Event ID|Ad ID|Impressions')};
ctx.SpreadsheetApp.getActiveSpreadsheet=()=>template;
ctx.SpreadsheetApp.newDataValidation=()=>({requireCheckbox:()=>({build:()=>true})});
ctx.PropertiesService.getScriptProperties=()=>({getProperty:()=>bound,setProperty:(_,id)=>bound=id});
assert.throws(()=>ctx.setup(),/template/);assert.equal(writes,0);
valid=true;ctx.setup();ctx.setup();assert.equal(bound,'sample');assert.equal(writes,1);
console.log('PASS: ID collision, template validation, formula refresh and repeat setup');
