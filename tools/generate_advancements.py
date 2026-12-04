import json
from pathlib import Path
root=Path(__file__).resolve().parents[1]
data=json.loads((root/'design/milestones.json').read_text(encoding='utf-8'))
out=root/'build/generated/advancements/data/zonezero_advancements/advancement'
import shutil
icons=json.loads((root/'art/icon_manifest.json').read_text(encoding='utf-8'))
if out.exists(): shutil.rmtree(out)
def write(name,obj):
 p=out/(name+'.json')
 p.parent.mkdir(parents=True,exist_ok=True)
 p.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
def node(name,title,desc,item,parent=None,hidden=False,challenge=False):
 d={'display':{'icon':{'id':item},'title':title,'description':desc,'frame':'challenge' if challenge else 'task','show_toast':parent is not None,'announce_to_chat':parent is not None,'hidden':hidden},'criteria':{'milestone':{'trigger':'minecraft:impossible'}}}
 if name in icons:
  d['display']['icon']={'id':'minecraft:paper','components':{'minecraft:custom_model_data':icons[name]['model_data']}}
 if parent: d['parent']='zonezero_advancements:'+parent
 else:
  d['display']['background']='minecraft:textures/block/deepslate.png'
  d['criteria']['milestone']['trigger']='minecraft:tick'
 write(name,d)
node('root','零號禁區','歡迎來到零號禁區。你負責寫下故事，墓碑負責記錄失敗的草稿。','minecraft:compass')
titles='初見殺|死亡回歸|某個人的日常|笑死，真的死了|我就爛|死神的老朋友|無限月讀|明日邊界|死亡擱淺|三百壯士，只有你|不死者的詛咒|亞人|死亡輪迴|半千次的告別|命運石之門|死侍|死神拒收|人類補完計畫|不滅的靈魂|緊急撤退|雨中的眼淚|向死亡獻上祝福|最後一次，真的|死亡之神'.split('|')
assert len(titles)==len(data['deaths'])
memes={300:'你各位啊',2100:'這很不科學',3900:'這不是肯德基',5600:'我全都要',7300:'蛤？還有喔？',8700:'這個我不能接受'}
for z in data['zombies']:
 if z['count'] in memes: z['title']=memes[z['count']]
all_titles=titles+[x['title'] for x in data['zombies']]+['Re：486']
assert len(all_titles)==len(set(all_titles))
death_flavor=['歡迎來到零號禁區，新手教學的最後一課：你會死。', '死亡並不可怕，可怕的是重生後發現裝備還在原地。', '每天起床、冒險、死亡、重來。某個人已經把這當上班。', '笑得太大聲，死神以為你在叫號。', '不是沒有技術，只是伺服器對你的敵意比較具體。', '死神的通訊錄終於不再顯示陌生來電。', '你開始懷疑這不是末日，而是一場永遠播不完的幻術。', '明天的你有無限可能，今天的你只剩屍體。', '物流業最忌諱的事，就是把自己也變成貨物。', '三百人份的陣亡報告，一個人就處理完了。', '離開冥界的手續越來越熟練，現在只要簽名。', '連自己都數不清死了幾次，幸好墓碑還記得。', '世界線又走錯了。好消息是墓碑已經不用重新刻。', '紀念碑的名字欄位倒是省下了一大筆預算。', '拯救世界以前，先試著拯救自己的裝備。', '嘴砲還在，角色沒了。再生能力仍是伺服器限定。', '死神說暫停受理；你以為那是挑戰邀請。', '人類補完計畫進度不明，死亡表格倒是填滿了。', '靈魂不滅，耐久度會滅，錢包也會滅。', '下次記得早一點往庇護所跑。遺書可不能當作返程票。', '那些掉在地上的裝備，就讓大雨替你保管。', '轉生女神已經把你從特別來賓改成例行公事。', '再死一次就收手。這句話已被列入伺服器都市傳說。', '死神請長假，說他已經找到可以代班的人。']
for i,(n,t) in enumerate(zip(data['deaths'],titles)):
 node('death/'+str(n),t,death_flavor[i]+'\n累計死亡 '+str(n)+' 次。','minecraft:skeleton_skull','root' if i==0 else 'death/'+str(data['deaths'][i-1]),challenge=n==1000)
node('death/486','Re：486','重來了 486 次，存檔點仍然不願給你請假。\n累計死亡 486 次。','minecraft:clock','death/450',True,True)
zombie_flavor=['一百隻倒下了。望向遠處的街道，你才發現事情遠遠沒有結束。', '陰屍走了二百隻，路上還是擠得跟尖峰時段一樣。', '你各位啊，排隊領盒飯，不要推人。', '本列車不提供站票，尤其不提供復活服務。', '庇護所的門鎖可以換新，彈匣可不可以也換到飽？', '夜間加班費尚未核准，感染者倒是準時到班。', '如果末日也有期末考，這份考卷恐怕要用子彈作答。', '寄生者終於知道什麼叫做強制退租。', '地獄已滿，請將多餘感染者送往其他營業據點。', '倖存者之間開始流傳你的傳說；殭屍則流傳避難指南。', '拉昆市年度優良清潔工，清潔工具為彈藥箱。', '末日親友團寄來祝福，附註：別再把鬧鐘設成屍吼。', '天亮前找到屋頂。找不到，那就替夜晚製造一些空位。', '來度假的人通常留下照片，你留下了一整片空沙灘。', '第七天本該休息，但感染者顯然沒有讀過行事曆。', '理智快見底了，手上的武器卻還沒有休息的意思。', '這項殭屍工程的唯一問題，是驗收對象始終過多。', '里程數增加得很快，幸好這份工作不用你自己出油錢。', '沒有源石技藝沒關係，實彈物理學也是一門技藝。', '人類的牆又往前推了一點。這次不用買建材。', '這很不科學：他們明明沒有繁殖，怎麼一直補貨？', '為了超級地球！不過在那之前，能先把自己的晚餐和明天的彈藥保住嗎？', '民主外送成功，收件人全數拒絕簽收。', '戰術人形運作正常；唯一的耗材是你的睡眠時間。', '沒有簡報，也沒有援軍。你只好自己處理門外那一大群感染者。', '願廢墟中的每一盞燈，都能等到出門尋找物資的人平安回來。', '警報解除。請稍等，下一個警報正在讀取。', '如果真有龍門近衛局，大概也會提醒你別把所有路障都當成掩體。', '退役手續只有一步。殭屍連退休金都領不到。', '一個人辦完群架的全部流程，連主持人都省了。', '庇護所在哪裡？希望你還沒把最後一張地圖弄丟。', '理智已歸零，請確認手上不是理智恢復劑的空瓶。', '獵人執照可用，唯獨無法刷卡領取彈藥。', '原本只想找點物資，回頭卻發現自己才是這片廢墟裡最可怕的魔物。', '惡魔獵人的年度績效表，最近多了一欄殭屍。', '義體溫度過高。彈藥消耗量比保固期限更令人擔心。', '你沒有軍隊，也沒有後援。所幸那一大群感染者現在也散得差不多了。', '下次收到黑球任務時，麻煩先看清楚退出鍵在哪。', '店員說本店只賣炸雞，你不要把戰利品放到櫃台。', '基準測試已結束：感染者全軍覆沒，基準機器還在冒煙。', '廢墟裡的孩子仍有明天，你的彈匣卻沒有下一發。', '哪怕是戰場女武神，也想有一天能坐在庇護所裡好好吃頓飯。', '裝甲核心最貴的不是機體，而是每分鐘彈藥帳單。', '末日留下太多無人解答的秘密。今天先帶著物資回家吧。', '派對結束，其他賓客全躺下了。幸好收拾現場的人還活著。', '陰影裡的腳步聲越來越多。你可不想讓庇護所也成為它們的巢穴。', '銀劍能對付怪物，實彈可以順便省去擦劍的時間。', '篝火旁有個不死人。你倒是很羨慕他能坐下來，不必一直找吃的。', '今晚的狩獵仍未結束。你的睡眠倒是早就結束了。', '感染者開始祈禱今天不要遇見你。你則祈禱明天還有足夠的彈藥。', '撕裂與粉碎不是清潔標準，但在這裡驗收得很快。', '灰燼很多，能帶回家的東西很少。至少你還留著火種。', '黃金律法暫停適用，廢土改採先開火再談。', '猶豫會敗北；沒有子彈也會，記得確認後者。', '火山已平息，倉庫的彈藥價格還在噴發。', '我全都要，並不是說要把感染者一起帶回家。', '銀手想要借用你的身體，先請他把彈藥費結清。', '紙箱偽裝有效，除非你在裡面忙著換彈匣。', '任務完成，無人發現。主要是發現的人都不在了。', '地獄之歌的安可曲只剩一種樂器：空彈殼。', '附近暫時安靜了一些，壞掉的裝備卻越來越多。倖存者的日常如此。', '暗區終於有霸主，只是霸主還在跟負重系統吵架。', '成功撤離的定義，是人和裝備都沒有留在讀取畫面。', '老兵不怕聽到槍聲，最怕聽到卡榫空響。', '沒有合約替你承擔風險。離開庇護所時，每一次選擇都算數。', '如果那個遙遠的帝國真能收到消息，想必也會對你的彈藥消耗表示敬意。', '為了帝皇！誰負責補給？……為了帝皇！', '這一帶終於安靜下來了。可惜清理滿地殘骸的人，依然是你自己。', '火終於熄了，街道只剩一片灰。幸好庇護所不是其中之一。', '最強士兵的身高不重要，瞄準才重要。', '轉職後工作內容很相似，只是尖耳朵變成了爛耳朵。', '如果廢土也有來生酒吧，光是你的戰績大概就能換到一整晚的故事。', '蛤？還有喔？你的彈藥商笑得比你大聲。', '王之財寶打開了，裡面只有一份逾期維修通知。', '無限劍製終於遇到真正的難題：無限磨刀。', '戰鬥力破表，探測器已申報公傷。', '自在極意的精髓，是回家時還記得自己住哪裡。', '領域展開後，感染者不必再看房租廣告。', '連你都忘記這是第幾次死裡逃生。今天就別再給自己找麻煩了。', '獨闖荒坂不是問題，問題是回程電梯一直停在不同樓層。', '下一次使徒來之前，能不能先讓你修好那扇快被撞爛的門？', '最終教條的門關上了。庇護所的門，還是得靠你自己鎖好。', '如果機械也會害怕，看到這片街道大概就會明白人類有多難纏。', '這次不是在模擬器裡。請不要按 Alt+F4 嘗試重生。', '絕對武力已取得，補給箱表示它只是路過。', '決勝時刻已經持續了整整八千多次，休息時間呢？', '這個我不能接受。感染者的意見也被收錄進附件。', '孤軍奮戰的斯巴達戰士，最需要的不是勳章，而是一個還有子彈的彈匣。', '黑夜還有火光；別看太久，記得防火。', '眾神已經不敢接你的戰績報表，說會影響士氣。', '黑牆以外的東西也開始設定拒絕存取名單。', '終止指令成功。系統提醒：這不代表你今天能提早下班。', '重啟文明以前，先確保今晚有乾淨的水、食物和一扇關得上的門。', '苦暗之火燃得很久，幸好這不是自家庇護所。', '天災預警：如果地圖出現你的座標，請立即撤離。', '如果夜城的 MaxTac 看見你，大概會懷疑這次該追的是誰。', '你或許已經不像普通人了。但回到庇護所後，還記得自己為什麼而戰嗎？', '你已是夜城的傳奇。希望人們記得的是名字，不是死因。', '月球的約定仍在那裡，彈藥錢可以稍後再算。', '一萬隻倒下了。這片廢墟還在，你也還在。今晚，願你睡個好覺。']
for i,z in enumerate(data['zombies']):
 n=z['count']
 node('zombie/'+str(n),z['title'],zombie_flavor[i]+'\n累計討伐 '+str(n)+' 隻殭屍。','minecraft:rotten_flesh','root' if i==0 else 'zombie/'+str(n-100),challenge=n%1000==0)
series=[
 ('genetics',data['genetics']['thresholds'],'仿生人會夢見電子羊嗎？|我不做人啦！|感染者的未來|超級士兵計畫|生命的奇蹟|零號生命體','投入基因技能點','minecraft:ghast_tear'),
 ('guns',data['guns']['thresholds'],'我需要一把槍|槍之勇者|薩科塔的天賦|這就是我的槍道|超夢射擊課|戰爭機器|企鵝物流|槍之惡魔|傳奇傭兵|人形兵器|零號戰爭兵器','投入槍械技能點','minecraft:crossbow'),
 ('exploration',list(range(1,8)),'|'.join(data['exploration']['names']),'抵達禁區第','minecraft:map'),
 ('economy',data['economy']['thresholds'],'戰爭，戰爭從未改變|廢土拾荒者|歐元？這裡只收瓶蓋！|廢土商人|資本主義的勝利|瓶蓋大亨|財富自由|廢土華爾街','持有瓶蓋','minecraft:gold_nugget')
]
flavor={'genetics': ['不知道今晚還會不會做夢。至少醒來時，你仍然認得自己的名字。', '不做人啦！不過房租和彈藥帳單依然照付。', '你的基因開始長出未來，感染者開始寫投訴信。', '身體比昨天更強了，庇護所的門卻沒有變得更寬。', '連感染者都開始懷疑，到底誰才是這場災難的倖存者。', '最初只想活下去。不知不覺間，你已經成了連自己都難以理解的存在。'], 'guns': ['在這裡，第一堂射擊課比第一堂急救課更容易通過。', '勇者裝備確認完畢，別忘了勇者也會忘記上彈。', '薩科塔的天賦開始顯現，至少你終於不會倒著拿槍。', '槍道第一要義：先確定槍口對著壞東西。', '超夢課程已結束；現實沒有暫停鍵，請繫好彈藥帶。', '戰爭機器開始運轉，燃料是彈藥，冷卻劑是你的耐心。', '企鵝物流到站，包裹已簽收，槍聲不在配送費內。', '惡魔也會確認你的持槍證，然後選擇換條路走。', '傭兵履歷增加一頁，醫療收據增加兩頁。', '人形兵器的最大弱點，是背包還有重量上限。', '你不需要援軍，你就是援軍。差一點忘了你還要吃飯。'], 'exploration': ['歡迎進入低風險區。低風險並不是零風險，請勿誤讀。', '輕度危險只是溫柔的稱呼，並不保證感染者也溫柔。', '警戒區建議保持安靜。如果聽到歡呼，請先確認是誰在歡呼。', '此處的危險等級上升，撤退時的說服成本也一併上升。', '霧太濃，什麼都看不見。好消息是敵人不一定同意你。', '極危險區的風景很美，前提是你有時間欣賞。', '再往前，連熟悉的街景都沒了。希望你還找得到回家的路。'], 'economy': ['以前隨手丟掉的瓶蓋，現在值得你彎腰撿起來。', '拾荒者的終極哲學：垃圾只是在錯的背包裡。', '夜城的歐元在本地不收，請去旁邊開一瓶汽水。', '開業大吉！目前最大的成本是經營者的存活率。', '廢土的資本主義終於勝利，唯獨物價沒有投降。', '有錢人的煩惱：瓶蓋越多，走路越像打擊樂器。', '財富自由不一定能買到安全，但至少能買到多幾次機會。', '華爾街已經沒了，你的資產報表倒是還活著。']}
for key,thresholds,names,desc,icon in series:
 names=names.split('|')
 assert len(names)==len(thresholds)
 all_titles.extend(names)
 for i,(n,t) in enumerate(zip(thresholds,names)):
  condition={'genetics':f'已投入 {n} 點基因技能點。','guns':f'已投入 {n} 點槍械技能點。','exploration':f'探索玩家可見的第 {n} 區。','economy':f'持有相當於 {n} 個瓶蓋的財產。'}[key]
  node(key+'/'+str(n),t,flavor[key][i]+'\n'+condition,icon,'root' if i==0 or key=='exploration' else key+'/'+str(thresholds[i-1]),challenge=i==len(names)-1)
assert len(all_titles)==len(set(all_titles))
hidden=json.loads((root/'design/hidden.json').read_text(encoding='utf-8'))['hidden']
# Only increasing thresholds for the same counter have a real chain.
hidden_groups={}
for h in hidden:
 if h['event']!='deaths': hidden_groups.setdefault(h['event'],[]).append(h['threshold'])
for values in hidden_groups.values(): values.sort()

def hidden_condition(key,n):
 conditions={
  'revived':'首次成功被其他玩家救起。',
  'revive_other':f'累計成功救援其他玩家 {n} 次。',
  'downed_death':'首次在倒地狀態下死亡。',
  'centipede_death':'首次被艾利克斯的生物蜈蚣擊殺。',
  'zombie_death':f'累計被殭屍擊殺 {n} 次。',
  'mutual_death':'與同一敵人在 5 秒（100 遊戲刻）內相互擊殺。',
  'player_death':'首次被其他玩家擊殺。',
  'fall_death':'首次因墜落死亡。',
  'drown_death':'首次因溺水死亡。',
  'fire_death':'首次因火焰相關傷害死亡。',
  'unarmed_zombie_kill':f'徒手擊殺 {n} 隻殭屍。',
  'gun_headshot_kill':'首次以槍械爆頭擊殺。',
  'melee_zombie_kill':f'累計以近戰武器擊殺 {n} 隻殭屍。',
  'guai_place':'首次放置乖乖。',
  'guai_varieties':f'放置 {n} 種不同顏色的乖乖。',
  'shelter_create':'首次成功建立私人庇護所。',
  'shelter_teleport':f'成功使用庇護所傳送石 {n} 次。',
  'midnight_food':'在遊戲時間 17500～18500 刻之間完成一次進食。',
  'alcohol':f'完成飲用酒類 {n} 次。',
  'herb_thrombosis':'首次因錯誤使用長春花而實際新增或延長血栓。',
  'both_trees_full':'完成基因與槍械技能樹的全部投入點數成就。',
  'medical_use':f'累計完成使用醫療用品 {n} 次。',
  'session_hours':f'連續在線 {n} 小時。',
  'low_health_teleport':'首次在生命值未滿一顆心時成功使用傳送石撤離。',
  'zone7_zombie_kill':f'累計在第七區內擊殺 {n} 隻同區殭屍。',
  'low_health_zombie_kill':'首次在生命值未滿一顆心時擊殺殭屍。',
  'peaceful_game_day':'存活且連續 24,000 遊戲刻未擊殺生物。',
  'core_complete':'完成死亡 1,000 次、殭屍 10,000 隻，以及兩套技能系列。',
 }
 return conditions[key]
hidden_flavor=['死神剛打開報到系統，隊友就把你的申請撤銷了。', '一次次把夥伴從死神手裡搶回來。有你在，回家的路就多了一分希望。', '最後一句話尚未說完，伺服器已經幫你按下結束鍵。', '牠有這麼多隻腳，怎麼還能跑得比你快？', '戰俘交換談判失敗。雙方同意改採墓園安置。', '隊友表示辨識標記很清楚，你表示看得太晚。', '相信自己可以飛很重要，相信有降落方式更重要。', '魚類的呼吸方式不提供臨時借用服務。', '烤箱溫度合適，食材選錯了。', '沒槍也沒刀，幸好拳頭不用裝填彈藥。至於手痛不痛，另當別論。', '工作時間最短的一次瞄準，可能也是目標最長的一秒。', '一千道傷痕讓刀刃很有資歷，你的手腕也很有資歷。', '機器可以壞，乖乖要放好。這是台灣的生存信仰。', '六種顏色都請到了，今天設備最好給點面子。', '地盤終於有了，以後就可以在家裡放心擔心外面的世界。', '最好的歸途，是回到家還有手握著傳送石的碎屑。', '凌晨的料理最香；如果有敲門聲，先別客氣開門。', '祝你今天還活著，明天的宿醉明天再處理。', '酒瓶堆得比你的食物還高。今天也先別跟肝臟談理想了。', '說明書最大的敵人，是自認不用讀說明書的你。', '兩套技能都點滿了；退休金呢？廢土沒有這項設定。', '藥包消耗得比子彈還快。至少這次買藥的人還能自己走回來。', '你的理智可能還在，睡意已經先一步投降了。', '不是逃跑，是戰術性返回家裡。附帶心跳低到快看不見。', '任務完成，不可能三個字被塗掉，只剩醫療費。', '你的手伸得夠多，死神已經開始認為你在搶生意。', '剩最後一口氣還敢反擊。打完才想起自己的藥包在哪裡。', '整整一天沒打架，殭屍還以為你放了特休。', '被感染者殺了五百次。它們恐怕早就把你當成每天準時送上門的熟客了。', '人類的讚歌由倖存者譜寫，伴奏是一整疊墓碑與空彈匣。']
for index,h in enumerate(hidden):
 if h['event']=='deaths': continue
 key=h['event']
 n=h['threshold']
 all_titles.append(h['title'])
 desc=h['description'] if 'description' in h else hidden_flavor[index]+'\n'+hidden_condition(key,n)
 thresholds=hidden_groups[key]
 index_in_chain=thresholds.index(n)
 parent='root' if index_in_chain==0 else 'hidden/'+key+'/'+str(thresholds[index_in_chain-1])
 node('hidden/'+key+'/'+str(n),h['title'],desc,'minecraft:echo_shard',parent,True,False)
assert len(all_titles)==236
assert len(all_titles)==len(set(all_titles))
assert len(list(out.rglob('*.json')))==237
print('Generated 236 achievements and one root.')


# Fixed slot coordinates in vanilla advancement-grid units (28 x 27 px).
# The server publishes these after vanilla's tree layout. Snake rows keep
# all sequential connections adjacent without placing a 100-node line.
layout={'root':(0,0)}
def snake(ids,x,y,width):
 for i,path in enumerate(ids):
  row,col=divmod(i,width)
  layout[path]=(x+(col if row%2==0 else width-1-col),y+row)
snake(['zombie/'+str(z['count']) for z in data['zombies']],0,1,10)
snake(['death/'+str(n) for n in data['deaths']],11,1,6)
layout['death/486']=(10,3) # optional side branch, adjacent to death/450
snake(['genetics/'+str(n) for n in data['genetics']['thresholds']],11,6,6)
snake(['guns/'+str(n) for n in data['guns']['thresholds']],11,7,6)
snake(['economy/'+str(n) for n in data['economy']['thresholds']],11,10,6)
snake(['exploration/'+str(n) for n in range(1,8)],0,12,17)
# Group repeated hidden counters in consecutive slots, then unique feats.
new_events=['faker','gg','listen_feel_think','the_part','little_rocket_man','no_one_left_behind','with_friends','still_something','courier_bank','skill_arborist','headshot_master','triple_threat','melee_warrior','ranged_soldier','roasted_centipede','overkill','nightmare_end','music_soothes','pathfinder','self_sufficient','big_fish','gold_rush','shura','iron_body','frenzied_flame','phantom_nightmare','active_four_hours','active_eight_hours','return_after_fortnight','c4_zombie_kill','three_twelve','rocket_zombie_kill','starvation_death','thirst_death']
ordered_hidden=[f'hidden/{key}/{n}' for key,values in sorted(hidden_groups.items(),key=lambda item:(len(item[1])==1,item[0])) if key not in new_events for n in values]
ordered_hidden.extend(f'hidden/{key}/{n}' for key in new_events for n in hidden_groups[key])
snake(ordered_hidden,0,13,17)
assert set(layout)==set(icons)
assert len(set(layout.values()))==len(layout)
# Resource outside the data pack namespace; loaded by server mixin once.
layout_file=root/'build/generated/advancements/zonezero_advancements_layout.properties'
layout_file.write_text(''.join(f'{path}={x},{y}\n' for path,(x,y) in sorted(layout.items())),encoding='ascii')
print('Generated compact 17-column grid for all 237 definitions.')
