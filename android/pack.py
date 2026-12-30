from pathlib import Path
p=Path('out/assets');p.mkdir(exist_ok=True,parents=True)
s=Path('../index.html').read_text(encoding='utf-8-sig')
s=s.replace('Join dive','Play offline').replace('<p id=msg>',"""<div style="margin-top:10px"><label><input type="checkbox" id="mole"> Play as the Mole</label></div><p id=msg>""").replace('3–8 PLAYERS &nbsp; / &nbsp; SOLO PRACTICE','''<button onclick="location.href=&quot;reef://join&quot;">Join Wi-Fi game</button>''')
s=s.replace("ws=new WebSocket('ws://'+location.host+'/play?name='+encodeURIComponent($('input').value))","ws=practice($('input').value,$('#mole').checked)")
s=s.replace('</script>',Path('offline.js').read_text(encoding='utf-8-sig')+'\n</script>')
assert 'ws=practice' in s and 'reef://join' in s
(p/'index.html').write_text(s,encoding='utf8')
