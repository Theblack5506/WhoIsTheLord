import subprocess as sp
from pathlib import Path
jdk=Path('C:/Program Files/Java/jdk-25/bin')
sp.run([jdk/'javac.exe','-encoding','UTF-8','-d','native-out/test','Room.java','RoomTest.java','ShipTest.java'],check=True)
sp.run([jdk/'java.exe','-ea','-cp','native-out/test','game.reef.whoisthelord.RoomTest'],check=True)

sp.run([jdk/'java.exe','-ea','-cp','native-out/test','game.reef.whoisthelord.ShipTest'],check=True)
